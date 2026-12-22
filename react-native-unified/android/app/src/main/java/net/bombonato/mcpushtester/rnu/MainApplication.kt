package net.bombonato.mcpushtester.rnu

import android.app.Application
import com.facebook.react.PackageList
import com.facebook.react.ReactApplication
import com.facebook.react.ReactHost
import com.facebook.react.ReactNativeApplicationEntryPoint.loadReactNative
import com.facebook.react.defaults.DefaultReactHost.getDefaultReactHost

class MainApplication : Application(), ReactApplication {

  override val reactHost: ReactHost by lazy {
    getDefaultReactHost(
      context = applicationContext,
      packageList =
        PackageList(this).packages.apply {
          add(McBridgePackage()) // ponte do app de teste (config persistida, restart, estado)
        },
    )
  }

  override fun onCreate() {
    super.onCreate()
    // O SFMCSdk precisa ser configurado ANTES do JavaScript (o plugin não configura pelo JS).
    McState.init(this)
    loadReactNative(this)
  }
}
