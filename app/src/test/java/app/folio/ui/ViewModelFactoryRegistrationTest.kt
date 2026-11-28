package app.folio.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Garante que todo ViewModel do app esteja registrado em [FolioViewModelFactory].
 *
 * A fábrica chama cada construtor diretamente (sem reflexão, para o R8 não removê-los no
 * build de release). A contrapartida é que um ViewModel novo esquecido na fábrica faria o
 * app fechar ao abrir a tela correspondente. Este teste pega esse esquecimento antes.
 */
class ViewModelFactoryRegistrationTest {

    private val sourceRoot = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    @Test
    fun `every ViewModel in the app is registered in the factory`() {
        val vmPattern = Regex("""class\s+(\w+ViewModel)\s*\(\s*private val container: AppContainer""")
        val viewModels = sourceRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { f -> vmPattern.findAll(f.readText()).map { it.groupValues[1] } }
            .toSet()
        assertThat(viewModels).isNotEmpty()

        val factory = sourceRoot.walkTopDown().first { it.name == "FolioViewModelFactory.kt" }.readText()
        val missing = viewModels.filterNot { factory.contains("$it::class.java -> $it(container)") }
        assertThat(missing).isEmpty()
    }

    @Test
    fun `factory does not use reflection to build view models`() {
        val factory = sourceRoot.walkTopDown().first { it.name == "FolioViewModelFactory.kt" }.readText()
        assertThat(factory).doesNotContain("getConstructor")
        assertThat(factory).doesNotContain("newInstance")
    }
}
