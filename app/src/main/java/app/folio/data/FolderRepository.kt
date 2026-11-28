package app.folio.data

import androidx.room.withTransaction
import app.folio.core.Clock
import app.folio.core.Ids
import app.folio.data.db.FolderEntity
import app.folio.data.db.FolioDatabase
import app.folio.model.Folder
import app.folio.model.MAX_FOLDER_DEPTH
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FolderException(message: String) : Exception(message)

/** Utilitários de árvore de pastas (puros, testáveis). */
object FolderTree {
    /** Profundidade de uma pasta (raiz = 1). */
    fun depth(id: String?, byId: Map<String, Folder>): Int {
        var d = 0
        var cur = id
        val seen = HashSet<String>()
        while (cur != null) {
            if (!seen.add(cur)) break
            val f = byId[cur] ?: break
            d++
            cur = f.parentId
        }
        return d
    }

    fun descendants(id: String, all: Collection<Folder>): List<Folder> {
        val children = all.groupBy { it.parentId }
        val out = mutableListOf<Folder>()
        val stack = ArrayDeque(children[id].orEmpty())
        val seen = HashSet<String>()
        while (stack.isNotEmpty()) {
            val f = stack.removeFirst()
            if (!seen.add(f.id)) continue
            out += f
            stack.addAll(children[f.id].orEmpty())
        }
        return out
    }

    /** Altura da subárvore (a própria pasta = 1). */
    fun height(id: String, all: Collection<Folder>): Int {
        val children = all.groupBy { it.parentId }
        fun h(x: String, guard: Int): Int =
            if (guard > 64) 1 else 1 + (children[x].orEmpty().maxOfOrNull { h(it.id, guard + 1) } ?: 0)
        return h(id, 0)
    }

    /** Caminho "Pai › Filha" para exibição. */
    fun path(id: String?, byId: Map<String, Folder>): List<Folder> {
        val out = mutableListOf<Folder>()
        var cur = id
        val seen = HashSet<String>()
        while (cur != null && seen.add(cur)) {
            val f = byId[cur] ?: break
            out.add(0, f)
            cur = f.parentId
        }
        return out
    }

    /**
     * Corrige uma árvore arbitrária (vinda de backup ou mesclagem): pais inexistentes
     * viram raiz, ciclos são quebrados e pastas além do nível máximo são reposicionadas.
     */
    fun normalize(folders: List<Folder>): List<Folder> {
        val byId = folders.associateBy { it.id }.toMutableMap()
        // 1. pais inexistentes ou ciclos -> raiz
        for (f in folders) {
            var cur: String? = f.parentId
            val seen = hashSetOf(f.id)
            var broken = false
            while (cur != null) {
                if (!seen.add(cur)) { broken = true; break }
                val p = byId[cur]
                if (p == null) { broken = true; break }
                cur = p.parentId
            }
            if (broken) byId[f.id] = byId.getValue(f.id).copy(parentId = null)
        }
        // 2. profundidade máxima: sobe a pasta até caber
        var changed = true
        var guard = 0
        while (changed && guard++ < 10) {
            changed = false
            for (f in byId.values.toList()) {
                val d = depth(f.id, byId)
                if (d > MAX_FOLDER_DEPTH) {
                    val path = path(f.id, byId)
                    val newParent = path[MAX_FOLDER_DEPTH - 2].id
                    byId[f.id] = f.copy(parentId = newParent)
                    changed = true
                }
            }
        }
        return folders.map { byId.getValue(it.id) }
    }
}

class FolderRepository(private val db: FolioDatabase, private val clock: Clock) {
    private val dao = db.folders()

    fun observeFolders(): Flow<List<Folder>> = dao.observeActive().map { l -> l.map { it.toModel() } }
    fun observeFolder(id: String): Flow<Folder?> = dao.observe(id).map { it?.toModel() }
    suspend fun getActive(): List<Folder> = dao.getActive().map { it.toModel() }

    suspend fun create(name: String, colorKey: String, iconKey: String, parentId: String?): String {
        val clean = name.trim()
        if (clean.isEmpty()) throw FolderException("Dê um nome à pasta.")
        return db.withTransaction {
            val active = dao.getActive().map { it.toModel() }.associateBy { it.id }
            if (parentId != null) {
                if (!active.containsKey(parentId)) throw FolderException("A pasta de destino não existe mais.")
                if (FolderTree.depth(parentId, active) >= MAX_FOLDER_DEPTH) {
                    throw FolderException("Limite de $MAX_FOLDER_DEPTH níveis de pastas atingido.")
                }
            }
            val now = clock.now()
            val id = Ids.newId(now)
            dao.upsert(
                FolderEntity(
                    id = id, parentId = parentId, name = clean, colorKey = colorKey, iconKey = iconKey,
                    position = dao.maxPosition(parentId) + 1, createdAt = now, updatedAt = now,
                    deletedAt = null, trashBatchId = null,
                ),
            )
            id
        }
    }

    suspend fun update(id: String, name: String, colorKey: String, iconKey: String) {
        val clean = name.trim()
        if (clean.isEmpty()) throw FolderException("Dê um nome à pasta.")
        val f = dao.get(id) ?: return
        dao.upsert(f.copy(name = clean, colorKey = colorKey, iconKey = iconKey, updatedAt = clock.now()))
    }

    /** Pastas válidas como destino ao mover [id] (sem ciclos e respeitando o limite de níveis). */
    suspend fun validMoveTargets(id: String): List<Folder> {
        val all = getActive()
        val byId = all.associateBy { it.id }
        val exclude = FolderTree.descendants(id, all).map { it.id }.toSet() + id
        val h = FolderTree.height(id, all)
        return all.filter { it.id !in exclude && FolderTree.depth(it.id, byId) + h <= MAX_FOLDER_DEPTH }
    }

    suspend fun canMoveToRoot(): Boolean = true

    suspend fun move(id: String, newParentId: String?) {
        db.withTransaction {
            val all = dao.getActive().map { it.toModel() }
            val byId = all.associateBy { it.id }
            val f = byId[id] ?: return@withTransaction
            if (newParentId != null) {
                if (newParentId == id || FolderTree.descendants(id, all).any { it.id == newParentId }) {
                    throw FolderException("Uma pasta não pode ser movida para dentro dela mesma.")
                }
                if (!byId.containsKey(newParentId)) throw FolderException("A pasta de destino não existe mais.")
                if (FolderTree.depth(newParentId, byId) + FolderTree.height(id, all) > MAX_FOLDER_DEPTH) {
                    throw FolderException("Mover para lá ultrapassaria o limite de $MAX_FOLDER_DEPTH níveis.")
                }
            }
            dao.upsert(f.toEntity().copy(parentId = newParentId, position = dao.maxPosition(newParentId) + 1, updatedAt = clock.now()))
        }
    }

    /** Conta o que irá para a lixeira junto com a pasta (para confirmação). */
    suspend fun contentsCount(id: String): Pair<Int, Int> {
        val all = getActive()
        val sub = FolderTree.descendants(id, all)
        val notes = db.notes().getActiveInFolders(sub.map { it.id } + id)
        return sub.size to notes.size
    }
}
