package app.myproxy.cert

import app.myproxy.runtime.CommandResult
import app.myproxy.runtime.CommandRunner
import app.myproxy.runtime.SystemCommandRunner
import java.nio.file.Path

enum class HostOs {
    Mac, Windows, Other;

    companion object {
        val current: HostOs
            get() = System.getProperty("os.name").lowercase().let {
                when {
                    it.contains("mac") -> Mac
                    it.contains("windows") -> Windows
                    else -> Other
                }
            }
    }
}

/** Checks and installs trust for the CA in the current user's store. The OS asks the user to confirm. */
class CaTrust(
    private val runner: CommandRunner = SystemCommandRunner,
    val os: HostOs = HostOs.current,
    private val home: Path = Path.of(System.getProperty("user.home")),
) {
    val canInstall: Boolean get() = os != HostOs.Other

    /** Null when this OS has no single trust store to ask. */
    fun isTrusted(ca: CaCertificate): Boolean? = when (os) {
        HostOs.Mac -> runner.run(
            listOf("security", "verify-cert", "-c", ca.file.toString(), "-l", "-L", "-p", "ssl"),
            15,
        ).ok
        HostOs.Windows -> runner.run(listOf("certutil", "-user", "-verifystore", "Root", ca.sha1), 15).ok
        HostOs.Other -> null
    }

    fun install(ca: CaCertificate): CommandResult = when (os) {
        HostOs.Mac -> runner.run(
            listOf(
                "security", "add-trusted-cert",
                "-r", "trustRoot",
                "-p", "ssl",
                "-p", "basic",
                "-k", home.resolve("Library/Keychains/login.keychain-db").toString(),
                ca.file.toString(),
            ),
            PROMPT_SECONDS,
        )
        HostOs.Windows -> runner.run(
            listOf("certutil", "-user", "-addstore", "Root", ca.file.toString()),
            PROMPT_SECONDS,
        )
        HostOs.Other -> CommandResult(-1, "Add ${ca.file} to your browser or system trust store.")
    }

    private companion object {
        /** Long enough to type a password into the OS dialog. */
        const val PROMPT_SECONDS = 180L
    }
}
