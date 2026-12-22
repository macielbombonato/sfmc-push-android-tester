package net.bombonato.mcpushtester.rn

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.messages.push.PushMessageManager

/** Recebe os pushes do FCM e entrega ao SDK do Marketing Cloud. */
class McFirebaseMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val isMc = PushMessageManager.isMarketingCloudPush(message)
        McState.log("FCM", "Push recebido (marketingCloud=$isMc, chaves=${message.data.keys})")
        if (isMc && McState.sdkConfigured) {
            MarketingCloudSdk.requestSdk { it.pushMessageManager.handleMessage(message) }
        }
    }

    override fun onNewToken(token: String) {
        McState.log("FCM", "Novo token FCM (${token.take(12)}…)")
        if (McState.sdkConfigured) {
            MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(token) }
        }
    }
}
