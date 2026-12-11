package ai.tambo.foundation.ngoma.bridge

import ai.tambo.foundation.ngoma.models.Session
import ai.tambo.tmodeler.field.operation.eq
import ai.tambo.tmodeler.field.operation.unaryPlus
import ai.tambo.tmodeler.ms.ext.*
import ai.tambo.tmodeler.scheduler.TGate
import ai.tambo.tmodeler.scheduler.TmsScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import ai.tambo.foundation.ngoma.models.User as UserModel

/** Comptes et session (M1 SI, module 1) : inscription, connexion, profil, suppression. */
class AccountBridgeTm : AccountBridge {

    /** L'utilisateur connecté, ou null. */
    private val me = MutableStateFlow<User?>(null)
    override val user: StateFlow<User?> = me

    /** Tous les comptes actifs. */
    private val everyone = MutableStateFlow<List<User>>(emptyList())
    override val users: StateFlow<List<User>> = everyone

    init {
        TGate.data { refreshUsers() }
    }

    // ---------- Lire ----------

    context(TmsScope)
    private fun refreshUsers() {
        everyone.value = UserModel.tms.build { order(+it._id) }
            .filter { !it.deleted_ }
            .map { toScreen(it) }
    }

    /** Le mot de passe ne sort jamais de la base : l'écran ne reçoit que ces quatre champs. */
    private fun toScreen(account: UserModel) = User(account.uiId, account.name_, account.bio_, account.joinedAt_)

    context(TmsScope)
    private fun findByIdentifier(identifier: String): UserModel? =
        UserModel.tms.build { filter(it.identifier eq identifier) }.firstOrNull()

    // ---------- Session ----------

    /** Au démarrage : reconnecte la personne restée connectée. */
    override suspend fun restoreSession(): User? {
        var restored: User? = null
        TGate.dataAwait {
            val session = Session.tms.build { order(+it._id) }.lastOrNull()
            if (session != null && session.currentUser.available() && !session.currentUser_.deleted_) {
                restored = connect(session.currentUser_)
            }
        }
        return restored
    }

    override suspend fun login(identifier: String, password: String): User {
        var connected: User? = null
        TGate.dataAwait {
            val account = findByIdentifier(clean(identifier))
            if (account != null && !account.deleted_ && Passwords.matches(password, account.passwordHash_)) {
                connected = openSession(account)
            }
        }
        return connected ?: error("Identifiant ou mot de passe incorrect.")
    }

    override suspend fun register(name: String, identifier: String, password: String): User {
        val cleanName = name.trim()
        val cleanIdentifier = clean(identifier)
        require(cleanName.isNotEmpty()) { "Écris ton nom." }
        require(cleanIdentifier.isNotEmpty()) { "Écris ton téléphone ou ton e-mail." }
        require(password.length >= 6) { "Le mot de passe doit contenir au moins 6 caractères." }

        var created: User? = null
        TGate.dataAwait {
            if (findByIdentifier(cleanIdentifier) == null) {
                val account = UserModel()
                account.name_ = cleanName
                account.identifier_ = cleanIdentifier
                account.passwordHash_ = Passwords.hash(password)
                account.joinedAt_ = System.currentTimeMillis()
                account.save()
                created = openSession(account)
            }
        }
        return created ?: error("Un compte existe déjà avec cet identifiant.")
    }

    override suspend fun logout() {
        TGate.dataAwait { closeSessions() }
        disconnect()
    }

    /** Enregistre la session, pour rester connecté au prochain démarrage. */
    context(TmsScope)
    private fun openSession(account: UserModel): User {
        closeSessions()
        val session = Session()
        session.currentUser_ = account
        session.save()
        return connect(account)
    }

    context(TmsScope)
    private fun closeSessions() {
        Session.tms.build { order(+it._id) }.forEach { it.delete() }
    }

    context(TmsScope)
    private fun connect(account: UserModel): User {
        CurrentUser.open(account)
        val screen = toScreen(account)
        me.value = screen
        refreshUsers()
        return screen
    }

    private fun disconnect() {
        CurrentUser.close()
        me.value = null
    }

    // ---------- Modifier et supprimer son compte ----------

    override fun updateProfile(name: String, bio: String) {
        TGate.data {
            val account = UserModel.tms.get(CurrentUser.id.toLong()) ?: return@data
            if (name.isNotBlank()) account.name_ = name.trim()
            account.bio_ = bio.trim()
            account.update()
            me.value = toScreen(account)
            refreshUsers()
        }
    }

    /** Suppression « douce » : la ligne reste, pour que ses messages et publications gardent un auteur. */
    override suspend fun deleteAccount() {
        TGate.dataAwait {
            val account = UserModel.tms.get(CurrentUser.id.toLong())
            if (account != null) {
                account.deleted_ = true
                account.name_ = "Compte supprimé"
                account.bio_ = ""
                account.identifier_ = "supprime-${account._id_}" // libère l'identifiant
                account.passwordHash_ = ""
                account.update()
            }
            closeSessions()
            refreshUsers()
        }
        disconnect()
    }

    private fun clean(identifier: String) = identifier.trim().lowercase()
}

/** On n'enregistre jamais un mot de passe : seulement son empreinte, mélangée à un « sel » aléatoire. */
private object Passwords {
    fun hash(password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return encode(salt) + ":" + encode(derive(password, salt))
    }

    fun matches(password: String, stored: String): Boolean {
        val parts = stored.split(":")
        if (parts.size != 2) return false
        val decoder = Base64.getDecoder()
        return MessageDigest.isEqual(derive(password, decoder.decode(parts[0])), decoder.decode(parts[1]))
    }

    private fun derive(password: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 120_000, 256))
            .encoded

    private fun encode(bytes: ByteArray) = Base64.getEncoder().encodeToString(bytes)
}