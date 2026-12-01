import android.util.Base64
import org.bouncycastle.crypto.generators.SCrypt
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

object PasswordHasher {

    private const val MEM_COST = 14
    private const val ROUNDS = 8          // scrypt "r"
    private const val PARALLELISM = 1     // Firebase always uses p = 1
    private const val KEY_LENGTH = 32

    // Read from local.properties (git-ignored) through BuildConfig
    private const val SIGNER_KEY_B64 = com.example.cargo.BuildConfig.PASSWORD_SIGNER_KEY
    private const val SALT_SEPARATOR_B64 = com.example.cargo.BuildConfig.PASSWORD_SALT_SEPARATOR

    private val signerKey = Base64.decode(SIGNER_KEY_B64, Base64.DEFAULT)
    private val saltSeparator = Base64.decode(SALT_SEPARATOR_B64, Base64.DEFAULT)

    /** Returns the base64 hash, comparable to Firebase's exported passwordHash. */
    fun hash(password: String, saltB64: String): String {
        val userSalt = Base64.decode(saltB64, Base64.DEFAULT)
        val derived = SCrypt.generate(
            password.toByteArray(Charsets.UTF_8),
            userSalt + saltSeparator,
            1 shl MEM_COST,   // N = 2^14
            ROUNDS,
            PARALLELISM,
            KEY_LENGTH
        )
        val cipher = Cipher.getInstance("AES/CTR/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(derived, "AES"),
            IvParameterSpec(ByteArray(16))
        )
        return Base64.encodeToString(cipher.doFinal(signerKey), Base64.NO_WRAP)
    }

    /** stored = "saltB64:hashB64" (the Firebase export's salt and passwordHash fields) */
    fun verify(password: String, stored: String): Boolean {
        val (saltB64, hashB64) = stored.split(":")
        val expected = Base64.decode(hashB64, Base64.DEFAULT)
        val actual = Base64.decode(hash(password, saltB64), Base64.DEFAULT)
        return java.security.MessageDigest.isEqual(expected, actual)
    }
}