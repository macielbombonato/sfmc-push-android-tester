import React, {useCallback, useEffect, useState} from 'react';
import {Info, Btn, Note, Screen, Section} from './ui';
import {
  InboxModule,
  MarketingCloudSdkModule,
  NativeState,
  PushModule,
  SFMCSdkModule,
  getState,
  hasNotificationPermission,
  isAndroid,
} from './bridge';
import {lastRegistration, onRegistration} from './registration';

const safe = async <T,>(f: () => Promise<T>): Promise<T | undefined> => {
  try {
    return await f();
  } catch {
    return undefined;
  }
};

export default function StatusScreen() {
  const [st, setSt] = useState<NativeState | null>(null);
  const [extra, setExtra] = useState<Record<string, any>>({});
  const [reg, setReg] = useState(lastRegistration());

  const refresh = useCallback(async () => {
    const state = await getState();
    setSt(state);
    const e: Record<string, any> = {};
    e.notif = await safe(hasNotificationPermission);
    if (state.sdkConfigured) {
      // requestSdk() só resolve com o SDK nativo configurado; o timeout evita travar a tela.
      const withTimeout = <T,>(p: Promise<T>) =>
        Promise.race([p, new Promise<T>((_, rej) => setTimeout(() => rej(new Error('timeout')), 8000))]);
      const mc = await safe(() => withTimeout(MarketingCloudSdkModule.requestSdk()));
      const core = await safe(() => withTimeout(SFMCSdkModule.requestSdk()));
      const push = await safe(() => withTimeout(PushModule.requestSdk()));
      const inbox = await safe(() => withTimeout(InboxModule.requestSdk()));
      e.deviceId = await safe(async () => mc!.getDeviceId());
      e.analytics = await safe(async () => mc!.isAnalyticsEnabled());
      e.piAnalytics = await safe(async () => mc!.isPiAnalyticsEnabled());
      e.tags = await safe(async () => mc!.getTags());
      e.contactKey = await safe(async () => core!.getProfileId());
      e.attrs = await safe(async () => core!.getAttributes());
      e.sdkState = await safe(async () => core!.getSdkState());
      e.token = await safe(async () => push!.getPushToken());
      e.push = await safe(async () => push!.isPushEnabled());
      e.inbox = await safe(async () => inbox!.isInboxEnabled());
    }
    setExtra(e);
  }, []);

  useEffect(() => {
    refresh();
    return onRegistration(() => setReg(lastRegistration()));
  }, [refresh]);

  if (!st) {
    return (
      <Screen>
        <Info label="Carregando..." />
      </Screen>
    );
  }

  const pending = JSON.stringify(st.sdk) !== JSON.stringify(st.applied);
  const ok = st.initMessage.startsWith('OK');
  const a = st.applied;

  return (
    <Screen>
      <Btn label="Atualizar" onPress={refresh} />
      {pending && (
        <Note text="Há configuração salva diferente da aplicada neste processo. Vá em SDK → 'Salvar e aplicar' para reiniciar o app." />
      )}
      {st.importedAtBoot && (
        <Note tone="ok" text="Config atualizada a partir do .env (run-android.sh / run-ios.sh)." />
      )}
      <Section title="Inicialização">
        <Info label="SDK (React Native)" value="@sfmc/react-native-marketingcloudsdk 2.x (plugin unificado)" />
        <Info label="Estado" value={st.initMessage} tone={ok ? 'ok' : 'err'} />
        <Info label="Pacote" value={st.packageName} />
        <Info label="Plataforma" value={st.platformVersion} />
        <Info label="Último registro confirmado" value={reg} />
      </Section>
      <Section title="Configuração ativa (Marketing Cloud)">
        <Info label="App ID" value={a.appId} />
        <Info label="Access Token" value={a.accessToken ? '•••• (' + a.accessToken.length + ' chars)' : ''} />
        <Info label="MID" value={a.mid} />
        <Info label="Server URL" value={a.serverUrl} />
        <Info label="Inbox" value={a.inboxEnabled} />
        <Info label="Analytics" value={a.analyticsEnabled} />
        <Info label="PI Analytics" value={a.piAnalyticsEnabled} />
        <Info label="Atrasar registro até Contact Key" value={a.delayRegistrationUntilContactKeyIsSet} />
      </Section>
      <Section title={isAndroid ? 'Firebase / FCM' : 'Push (APNs)'}>
        {isAndroid && (
          <>
            <Info label="Firebase (google-services.json no build)" value={st.firebaseReady} tone={st.firebaseReady ? 'ok' : 'err'} />
            <Info label="Sender ID" value={st.senderId} />
          </>
        )}
        <Info label={isAndroid ? 'Token FCM (PushModule)' : 'Token APNs (PushModule)'} value={extra.token} />
        <Info label="Permissão de notificação" value={extra.notif} tone={extra.notif ? 'ok' : 'warn'} />
        <Info label="Push habilitado" value={extra.push} />
      </Section>
      <Section title="Dispositivo / Contato (SDK)">
        <Info label="Device ID" value={extra.deviceId} />
        <Info label="Contact Key (profileId)" value={extra.contactKey} />
        <Info label="Inbox habilitada" value={extra.inbox} />
        <Info label="Analytics" value={extra.analytics} />
        <Info label="PI Analytics" value={extra.piAnalytics} />
        <Info label="Atributos" value={extra.attrs ? JSON.stringify(extra.attrs) : ''} />
        <Info label="Tags" value={extra.tags ? JSON.stringify(extra.tags) : ''} />
        <Info label="Estado do SDK (getSdkState)" value={extra.sdkState ? JSON.stringify(extra.sdkState) : ''} />
      </Section>
    </Screen>
  );
}
