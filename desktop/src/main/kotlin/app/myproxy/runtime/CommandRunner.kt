package app.myproxy.runtime

import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

data class CommandResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

fun interface CommandRunner {
    fun run(command: List<String>, timeoutSeconds: Long): CommandResult
}

/** Runs a command without a shell. A missing binary or a timeout is a failed result, not an exception. */
object SystemCommandRunner : CommandRunner {
    override fun run(command: List<String>, timeoutSeconds: Long): CommandResult {
        val process = try {
            ProcessBuilder(command).redirectErrorStream(true).start()
        } catch (error: java.io.IOException) {
            return CommandResult(-1, error.message ?: "Could not run ${command.first()}")
        }
        process.outputStream.close()
        val output = CompletableFuture.supplyAsync {
            runCatching { process.inputStream.bufferedReader().readText() }.getOrDefault("")
        }
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return CommandResult(-1, "${command.first()} did not finish in $timeoutSeconds seconds")
        }
        // A daemon forked by the command (adb start-server) can keep the pipe open.
        val text = runCatching { output.get(3, TimeUnit.SECONDS) }.getOrDefault("")
        return CommandResult(process.exitValue(), text.trim())
    }
}
