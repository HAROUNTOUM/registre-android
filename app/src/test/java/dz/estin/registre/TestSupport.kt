package dz.estin.registre

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import dz.estin.registre.core.network.Me
import dz.estin.registre.core.network.Role
import dz.estin.registre.core.network.SignedIn
import dz.estin.registre.core.session.SessionStore
import dz.estin.registre.core.session.TokenCipher
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Visible in the stored file: proves that the token goes through the cipher. */
object ReversingCipher : TokenCipher {
    override fun encrypt(plain: String) = "enc:" + plain.reversed()
    override fun decrypt(encrypted: String) = encrypted.removePrefix("enc:").takeIf { it != encrypted }?.reversed()
}

fun signedIn(token: String = "secret-token", role: Role = Role.STUDENT) =
    SignedIn(token, Me(id = 1, name = "Sara Benali", role = role))

fun sessionStore(file: File, scope: CoroutineScope, server: String = "https://default.test") =
    SessionStore(PreferenceDataStoreFactory.create(scope = scope) { file }, ReversingCipher, server, scope)

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}
