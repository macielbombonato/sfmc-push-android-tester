import React, {useEffect, useState} from 'react';
import {Text} from 'react-native';
import {Btn, Field, Info, KVEditor, Note, Screen, Section, Toggle} from './ui';
import {
  KV,
  MC,
  appLog,
  clearJsLogs,
  getJsLogs,
  hasNotificationPermission,
  nativeLogs,
  requestNotificationPermission,
  subscribeLogs,
} from './bridge';
import {CustomEvent} from 'react-native-marketingcloudsdk';

export default function ToolsScreen() {
  const [push, setPush] = useState(false);
  const [analytics, setAnalytics] = useState(false);
  const [piAnalytics, setPiAnalytics] = useState(false);
  const [perm, setPerm] = useState(false);
  const [logging, setLogging] = useState(false);
  const [evName, setEvName] = useState('');
  const [evAttrs, setEvAttrs] = useState<KV[]>([]);
  const [logs, setLogs] = useState<string[]>([]);
  const [note, setNote] = useState('');

  const loadLogs = async () => {
    const native = await nativeLogs().catch(() => []);
    setLogs([...native, ...getJsLogs()].sort());
  };

  useEffect(() => {
    (async () => {
      try {
        setPush(await MC.isPushEnabled());
        setAnalytics(await MC.isAnalyticsEnabled());
        setPiAnalytics(await MC.isPiAnalyticsEnabled());
      } catch {}
      setPerm(await hasNotificationPermission());
    })();
    loadLogs();
    return subscribeLogs(loadLogs);
  }, []);

  const track = () => {
    if (!evName.trim()) {
      return;
    }
    const attrs: Record<string, string> = {};
    evAttrs.filter(a => a.key.trim()).forEach(a => (attrs[a.key.trim()] = a.value));
    MC.track(new CustomEvent(evName.trim(), attrs));
    appLog('Evento', `Enviado: ${evName.trim()} ${JSON.stringify(attrs)}`);
    setNote(`Evento "${evName.trim()}" enviado ao SDK.`);
  };

  return (
    <Screen>
      <Section title="Permissões e push">
        <Info label="Permissão de notificação (Android 13+)" value={perm} tone={perm ? 'ok' : 'warn'} />
        {!perm && (
          <Btn
            label="Pedir permissão de notificação"
            onPress={async () => {
              await requestNotificationPermission();
              setTimeout(async () => setPerm(await hasNotificationPermission()), 1500);
            }}
          />
        )}
        <Toggle
          label="Push habilitado (SDK)"
          value={push}
          onChange={v => {
            v ? MC.enablePush() : MC.disablePush();
            setPush(v);
          }}
        />
        <Toggle label="Analytics" value={analytics} onChange={v => { MC.setAnalyticsEnabled(v); setAnalytics(v); }} />
        <Toggle label="PI Analytics" value={piAnalytics} onChange={v => { MC.setPiAnalyticsEnabled(v); setPiAnalytics(v); }} />
        <Toggle
          label="Log verboso do SDK (logcat)"
          value={logging}
          onChange={v => {
            v ? MC.enableLogging() : MC.disableLogging();
            setLogging(v);
          }}
        />
        <Btn kind="outline" label="Registrar estado do SDK no logcat" onPress={() => MC.logSdkState()} />
        <Text style={{fontSize: 12, marginTop: 6}}>
          In-app messages são exibidas automaticamente pelo SDK nativo quando disparadas pela plataforma
          (ex.: ao abrir o app).
        </Text>
      </Section>
      <Section title="Evento customizado">
        <Field label="Nome do evento" value={evName} onChange={setEvName} />
        <KVEditor items={evAttrs} onChange={setEvAttrs} />
        <Btn label="Enviar evento" onPress={track} />
        {note ? <Note tone="ok" text={note} /> : null}
      </Section>
      <Section title="Log do app">
        <Btn kind="outline" label="Atualizar" onPress={loadLogs} />
        <Btn kind="outline" label="Limpar log (JS)" onPress={() => { clearJsLogs(); loadLogs(); }} />
        {logs.length === 0 ? <Text>Sem registros.</Text> : logs.map((l, i) => (
          <Text key={i} selectable style={{fontSize: 11, fontFamily: 'monospace'}}>{l}</Text>
        ))}
      </Section>
    </Screen>
  );
}
