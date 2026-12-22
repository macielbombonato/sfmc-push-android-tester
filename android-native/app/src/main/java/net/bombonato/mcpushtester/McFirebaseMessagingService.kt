package net.bombonato.mcpushtester

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.pushfeature.push.PushMessageManager

/** Recebe os pushes do FCM e entrega ao SDK do Marketing Cloud. */
class McFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        // Só mensagens enviadas pelo Marketing Cloud devem ir para o SDK; o resto é ignorado por ele.
        val isMc = PushMessageManager.isMarketingCloudPush(message)
        AppLog.i("FCM", "Push recebido (marketingCloud=$isMc, chaves=${message.data.keys})")
        if (isMc && McApplication.sdkConfigured) {
            PushFeature.requestSdk { it.getPushMessageManager().handleMessage(message) }
        }
    }

    override fun onNewToken(token: String) {
        AppLog.i("FCM", "Novo token FCM (${token.take(12)}…)")
        // Ao definir o token, o SDK dispara um registro atualizado ao Marketing Cloud.
        if (McApplication.sdkConfigured) {
            PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) }
        }
    }
}
