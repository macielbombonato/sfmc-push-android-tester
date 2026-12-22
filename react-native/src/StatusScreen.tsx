import React, {useCallback, useEffect, useState} from 'react';
import {Platform} from 'react-native';
import {Info, Btn, Note, Screen, Section} from './ui';
import {
  MC,
  NativeState,
  getFcmToken,
  getState,
  hasNotificationPermission,
} from './bridge';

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

  const refresh = useCallback(async () => {
    const state = await getState();
    setSt(state);
    const ready = state.sdkConfigured;
    const e: Record<string, any> = {};
    e.notif = await safe(hasNotificationPermission);
    e.fcm = await safe(getFcmToken);
    if (ready) {
      e.deviceId = await safe(() => MC.getDeviceId());
      e.token = await safe(() => MC.getSystemToken());
      e.contactKey = await safe(() => MC.getContactKey());
      e.push = await safe(() => MC.isPushEnabled());
      e.analytics = await safe(() => MC.isAnalyticsEnabled());
      e.piAnalytics = await safe(() => MC.isPiAnalyticsEnabled());
      e.attrs = await safe(() => MC.getAttributes());
      e.tags = await safe(() => MC.getTags());
    }
    setExtra(e);
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  if (!st) {
    return (
      <Screen>
        <Info label="Carregando..." />
      </Screen>
    );
  }

  const pending =
    JSON.stringify(st.sdk) !== JSON.stringify(st.applied) ||
    JSON.stringify(st.firebase) !== JSON.stringify(st.appliedFirebase);
  const ok = st.initMessage.startsWith('OK');
  const a = st.applied;

  return (
    <Screen>
      <Btn label="Atualizar" onPress={refresh} />
      {pending && (
        <Note text="Há configuração salva diferente da aplicada neste processo. Vá em SDK → 'Salvar e aplicar' para reiniciar o app." />
      )}
      {st.importedAtBoot && (
        <Note
          tone="ok"
          text="Config atualizada a partir de google-services.json / .env (run.sh)."
        />
      )}
      <Section title="Inicialização">
        <Info label="SDK (React Native)" value="react-native-marketingcloudsdk 9.0.0" />
        <Info label="Versão do SDK nativo" value={st.sdkVersion} />
        <Info label="Estado" value={st.initMessage} tone={ok ? 'ok' : 'err'} />
        <Info label="Pacote" value={st.packageName} />
        {Platform.OS === 'android' && <Info label="Android API" value={st.androidApi} />}
        <Info label="Último registro confirmado" value={st.lastRegistration} />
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
      <Section title={Platform.OS === 'android' ? 'Firebase / FCM' : 'Push (APNs)'}>
        {Platform.OS === 'android' && (<>
        <Info label="FirebaseApp inicializado" value={st.firebaseReady} tone={st.firebaseReady ? 'ok' : 'err'} />
        <Info label="Project ID" value={st.appliedFirebase.projectId} />
        <Info label="Application ID" value={st.appliedFirebase.applicationId} />
        <Info label="Sender ID" value={st.appliedFirebase.senderId} />
        </>)}
        <Info label={Platform.OS === 'android' ? 'Token FCM' : 'Token APNs'} value={extra.fcm} />
        <Info label="Permissão de notificação" value={extra.notif} tone={extra.notif ? 'ok' : 'warn'} />
      </Section>
      <Section title="Dispositivo / Contato (SDK)">
        <Info label="Device ID" value={extra.deviceId} />
        <Info label="System Token (push)" value={extra.token} />
        <Info label="Contact Key" value={extra.contactKey} />
        <Info label="Push habilitado" value={extra.push} />
        <Info label="Analytics" value={extra.analytics} />
        <Info label="PI Analytics" value={extra.piAnalytics} />
        <Info label="Atributos" value={extra.attrs ? JSON.stringify(extra.attrs) : ''} />
        <Info label="Tags" value={extra.tags ? JSON.stringify(extra.tags) : ''} />
      </Section>
    </Screen>
  );
}
