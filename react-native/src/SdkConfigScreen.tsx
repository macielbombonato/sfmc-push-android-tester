import React, {useEffect, useRef, useState} from 'react';
import {Alert, Platform} from 'react-native';
import {Btn, Field, Note, Screen, Section, Toggle} from './ui';
import {
  DEFAULT_FIREBASE,
  DEFAULT_SDK,
  FirebaseSettings,
  SdkSettings,
  getState,
  mergeFirebase,
  mergeSdk,
  parseGoogleServices,
  resetAll,
  restartApp,
  saveFirebase,
  saveSdk,
  validateSdk,
} from './bridge';

export default function SdkConfigScreen() {
  const [sdk, setSdk] = useState<SdkSettings>(DEFAULT_SDK);
  const [fb, setFb] = useState<FirebaseSettings>(DEFAULT_FIREBASE);
  const [loaded, setLoaded] = useState(false);
  const [importText, setImportText] = useState('');
  const [msg, setMsg] = useState('');
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    getState().then(st => {
      setSdk(mergeSdk(st.sdk));
      setFb(mergeFirebase(st.firebase));
      setLoaded(true);
    });
  }, []);

  // Autosave (debounce): o que você digita é mantido para testes futuros.
  useEffect(() => {
    if (!loaded) {
      return;
    }
    if (timer.current) {
      clearTimeout(timer.current);
    }
    timer.current = setTimeout(() => {
      saveSdk(sdk);
      saveFirebase(fb);
    }, 400);
    return () => {
      if (timer.current) {
        clearTimeout(timer.current);
      }
    };
  }, [sdk, fb, loaded]);

  const errors = validateSdk(sdk, fb);
  const up = (p: Partial<SdkSettings>) => setSdk({...sdk, ...p});
  const upFb = (p: Partial<FirebaseSettings>) => setFb({...fb, ...p});

  const apply = async () => {
    await saveSdk(sdk);
    await saveFirebase(fb);
    await restartApp();
  };

  const doImport = async () => {
    try {
      const text = importText.trim();
      const root = JSON.parse(text);
      const parts: string[] = [];
      let nextSdk = sdk;
      let nextFb = fb;
      if (root.project_info) {
        const f = await parseGoogleServices(text);
        if (f) {
          nextFb = f;
          parts.push('google-services.json');
        }
      }
      if (['appId', 'accessToken', 'mid', 'serverUrl'].some(k => k in root)) {
        nextSdk = {
          ...sdk,
          appId: root.appId ?? sdk.appId,
          accessToken: root.accessToken ?? sdk.accessToken,
          mid: root.mid ?? sdk.mid,
          serverUrl: root.serverUrl ?? sdk.serverUrl,
        };
        parts.push('config do Marketing Cloud');
      }
      if (root.firebase) {
        nextFb = {...nextFb, ...root.firebase};
        parts.push('bloco firebase');
      }
      setSdk(nextSdk);
      setFb(nextFb);
      setMsg(
        parts.length
          ? `Importado: ${parts.join('; ')}. Revise e toque em Salvar e aplicar.`
          : 'Nenhum campo reconhecido no JSON.',
      );
    } catch (e: any) {
      setMsg('JSON inválido: ' + e.message);
    }
  };

  const reset = () =>
    Alert.alert(
      'Reset total',
      'Apaga TODOS os dados do app (config, perfil, registro do SDK). Continuar?',
      [
        {text: 'Cancelar', style: 'cancel'},
        {text: 'Apagar', style: 'destructive', onPress: () => resetAll()},
      ],
    );

  return (
    <Screen>
      <Note
        tone="ok"
        text="O SDK só é configurado uma vez por processo: depois de editar, use 'Salvar e aplicar' (o app reinicia). Também dá para colocar .env e google-services.json na pasta e rodar ./run.sh."
      />
      <Section title="Marketing Cloud Engagement">
        <Field label="App ID (UUID)" value={sdk.appId} onChange={v => up({appId: v})} />
        <Field label="Access Token (24 caracteres)" value={sdk.accessToken} secret onChange={v => up({accessToken: v})} />
        <Field label="MID (opcional)" value={sdk.mid} onChange={v => up({mid: v})} />
        <Field label="Server URL (https://…device.marketingcloudapis.com/)" value={sdk.serverUrl} keyboard="url" onChange={v => up({serverUrl: v})} />
        <Toggle label="Inbox habilitado" value={sdk.inboxEnabled} onChange={v => up({inboxEnabled: v})} />
        <Toggle label="Analytics" value={sdk.analyticsEnabled} onChange={v => up({analyticsEnabled: v})} />
        <Toggle label="PI Analytics" value={sdk.piAnalyticsEnabled} onChange={v => up({piAnalyticsEnabled: v})} />
        <Toggle
          label="Atrasar registro até definir Contact Key"
          hint="O registro só é enviado depois do setContactKey."
          value={sdk.delayRegistrationUntilContactKeyIsSet}
          onChange={v => up({delayRegistrationUntilContactKeyIsSet: v})}
        />
        <Toggle
          label="Marcar inbox como lida ao abrir a notificação"
          value={sdk.markInboxReadOnNotificationOpen}
          onChange={v => up({markInboxReadOnNotificationOpen: v})}
        />
      </Section>
      {Platform.OS === 'android' && (
      <Section title="Firebase (FCM do app de teste)">
        <Field label="Project ID" value={fb.projectId} onChange={v => upFb({projectId: v})} />
        <Field label="Application ID (1:…:android:…)" value={fb.applicationId} onChange={v => upFb({applicationId: v})} />
        <Field label="API Key" value={fb.apiKey} secret onChange={v => upFb({apiKey: v})} />
        <Field label="Sender ID (project number)" value={fb.senderId} onChange={v => upFb({senderId: v})} />
      </Section>
      )}
      {errors.length > 0 && <Note text={errors.join('\n')} />}
      <Btn label="Salvar e aplicar (reinicia o app)" onPress={apply} disabled={errors.length > 0} />
      <Section title="Importar JSON">
        <Field
          label="Cole um JSON de config (no Android, também aceita google-services.json)"
          value={importText}
          onChange={setImportText}
          multiline
        />
        <Btn kind="outline" label="Importar" onPress={doImport} />
        {msg ? <Note tone="ok" text={msg} /> : null}
      </Section>
      <Btn kind="danger" label="Reset total" onPress={reset} />
    </Screen>
  );
}
