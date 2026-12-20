package os.vesper.launcher

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** AES-256 encrypted key/value storage backed by the Android Keystore, with corruption recovery. */
class SecureStore(private val ctx: Context, private val name: String) {
    private val sp: SharedPreferences = createSafe()

    private fun create(): SharedPreferences {
        val masterKey = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            ctx,
            name,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun createSafe(): SharedPreferences = try {
        create()
    } catch (e: Exception) {
        // Never silently delete encrypted user data when the Keystore is unavailable.
        // Surface the failure so the app can be repaired without destructive recovery.
        throw IllegalStateException(
            "Vesper encrypted storage is unavailable; existing preferences were preserved.", e
        )
    }

    fun get(k: String): String? = try { sp.getString(k, null) } catch (_: Exception) { null }
    fun put(k: String, v: String) { try { sp.edit().putString(k, v).apply() } catch (_: Exception) {} }
    fun remove(k: String) { try { sp.edit().remove(k).apply() } catch (_: Exception) {} }
    fun all(): Map<String, *> = try { sp.all } catch (_: Exception) { emptyMap<String, Any>() }
}
