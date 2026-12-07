package app.mycar.platform.shell

import android.content.Context
import android.system.Os
import dadb.AdbKeyPair
import java.io.File
import java.io.RandomAccessFile
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal class ShizukuAdbIdentity(context: Context) {
    private val directory = File(context.noBackupFilesDir, "shizuku-adb")

    @Synchronized
    fun load(): AdbKeyPair {
        check(directory.isDirectory || directory.mkdir())
        Os.chmod(directory.path, OWNER_DIRECTORY)
        val identity = File(directory, "identity")
        if (!identity.exists()) generate(identity)
        val privateKey = File(identity, PRIVATE_KEY)
        val publicKey = File(identity, PUBLIC_KEY)
        check(privateKey.isFile && publicKey.isFile)
        return AdbKeyPair.read(privateKey, publicKey)
    }

    private fun generate(identity: File) {
        val staged = Files.createTempDirectory(directory.toPath(), "key-").toFile()
        try {
            Os.chmod(staged.path, OWNER_DIRECTORY)
            val privateKey = File(staged, PRIVATE_KEY)
            val publicKey = File(staged, PUBLIC_KEY)
            AdbKeyPair.generate(privateKey, publicKey)
            publicKey.writeText(publicKey.readText().substringBefore(' ') + " saqr@jetour")
            for (file in listOf(privateKey, publicKey)) {
                Os.chmod(file.path, OWNER_FILE)
                RandomAccessFile(file, "rw").use { it.fd.sync() }
            }
            // Publish the complete pair at once. An incomplete pair must never replace an approved key.
            Files.move(staged.toPath(), identity.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            staged.deleteRecursively()
        }
    }

    private companion object {
        const val PRIVATE_KEY = "adbkey"
        const val PUBLIC_KEY = "adbkey.pub"
        const val OWNER_DIRECTORY = 0b111000000
        const val OWNER_FILE = 0b110000000
    }
}
