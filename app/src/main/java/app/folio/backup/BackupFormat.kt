package app.folio.backup

import app.folio.data.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Formato do arquivo .folio (ZIP):
 *
 *   manifest.json  -> metadados, versões, contagens e SHA-256 de cada arquivo
 *   data.json      -> todos os dados em formato lógico (independente do esquema SQLite)
 *
 * O formato é versionado por [BackupManifest.formatVersion]. Versões novas do app devem
 * continuar lendo todas as versões anteriores.
 */
object BackupFormat {
    const val FORMAT_ID = "folio-backup"
    const val CURRENT_VERSION = 1
    const val MANIFEST = "manifest.json"
    const val DATA = "data.json"
    const val EXTENSION = "folio"

    /** Limite defensivo contra arquivos malformados ("zip bomb"). */
    const val MAX_ENTRY_BYTES = 256L * 1024 * 1024

    val json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}

@Serializable
data class BackupCounts(
    val folders: Int = 0,
    val notes: Int = 0,
    val blocks: Int = 0,
    val copyHistory: Int = 0,
)

@Serializable
data class BackupManifest(
    val format: String = BackupFormat.FORMAT_ID,
    val formatVersion: Int = BackupFormat.CURRENT_VERSION,
    val appVersionName: String = "",
    val appVersionCode: Int = 0,
    val databaseSchemaVersion: Int = 0,
    val createdAt: Long = 0,
    val device: String = "",
    val counts: BackupCounts = BackupCounts(),
    /** nome do arquivo -> sha256 em hexadecimal */
    val files: Map<String, String> = emptyMap(),
)

@Serializable
data class BackupFolder(
    val id: String,
    val parentId: String? = null,
    val name: String,
    val colorKey: String = "sage",
    val iconKey: String = "folder",
    val position: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val trashBatchId: String? = null,
)

@Serializable
data class BackupNote(
    val id: String,
    val folderId: String? = null,
    val title: String = "",
    val colorKey: String? = null,
    val kind: String = "permanent",
    val expiresAt: Long? = null,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val deletedAt: Long? = null,
    val trashBatchId: String? = null,
    val trashReason: String? = null,
    val revision: Int = 1,
)

@Serializable
data class BackupBlock(
    val id: String,
    val noteId: String,
    val position: Int,
    val type: String,
    val payload: JsonObject = JsonObject(emptyMap()),
    val starred: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
)

@Serializable
data class BackupCopy(
    val id: String,
    val text: String,
    val label: String = "",
    val noteId: String? = null,
    val copiedAt: Long = 0,
)

@Serializable
data class BackupData(
    val folders: List<BackupFolder> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val blocks: List<BackupBlock> = emptyList(),
    val copyHistory: List<BackupCopy> = emptyList(),
    val settings: Settings? = null,
)
