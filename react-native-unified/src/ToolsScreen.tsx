import React, {useEffect, useState} from 'react';
import {Text} from 'react-native';
import {Btn, Field, Info, KVEditor, Note, Screen, Section, Toggle} from './ui';
import {
  KV,
  MarketingCloudSdkModule,
  PushModule,
  SFMCSdkModule,
  appLog,
  clearJsLogs,
  getJsLogs,
  hasNotificationPermission,
  nativeLogs,
  requestNotificationPermission,
  subscribeLogs,
} from './bridge';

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
        setPush(await (await PushModule.requestSdk()).isPushEnabled());
        const mc = await MarketingCloudSdkModule.requestSdk();
        setAnalytics(await mc.isAnalyticsEnabled());
        setPiAnalytics(await mc.isPiAnalyticsEnabled());
      } catch {}
      setPerm(await hasNotificationPermission());
    })();
    loadLogs();
    return subscribeLogs(loadLogs);
  }, []);

  const mcDo = (f: (m: any) => void) => async () => {
    try {
      f(await MarketingCloudSdkModule.requestSdk());
    } catch (e: any) {
      setNote('Erro: ' + (e?.message ?? e));
    }
  };

  const track = async () => {
    if (!evName.trim()) {
      return;
    }
    const attrs: Record<string, string> = {};
    evAttrs.filter(a => a.key.trim()).forEach(a => (attrs[a.key.trim()] = a.value));
    try {
      const core = await SFMCSdkModule.requestSdk();
      // Evento customizado do SDK unificado (objType + name + attributes).
      core.track({objType: 'CustomEvent', name: evName.trim(), attributes: attrs});
      appLog('Evento', `Enviado: ${evName.trim()} ${JSON.stringify(attrs)}`);
      setNote(`Evento "${evName.trim()}" enviado ao SDK.`);
    } catch (e: any) {
      setNote('Erro: ' + (e?.message ?? e));
    }
  };

  return (
    <Screen>
      <Section title="Permissões e push">
        <Info label="Permissão de notificação" value={perm} tone={perm ? 'ok' : 'warn'} />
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
            PushModule.requestSdk().then(p => (v ? p.enablePush() : p.disablePush()));
            setPush(v);
          }}
        />
        <Toggle label="Analytics" value={analytics} onChange={v => { mcDo(m => (v ? m.enableAnalytics() : m.disableAnalytics()))(); setAnalytics(v); }} />
        <Toggle label="PI Analytics" value={piAnalytics} onChange={v => { mcDo(m => (v ? m.enablePiAnalytics() : m.disablePiAnalytics()))(); setPiAnalytics(v); }} />
        <Toggle
          label="Log verboso do SDK (logcat / Console)"
          value={logging}
          onChange={v => {
            mcDo(m => (v ? m.enableLogging() : m.disableLogging()))();
            SFMCSdkModule.requestSdk().then(c => c.setLogging(v ? 'DEBUG' : 'NONE'));
            setLogging(v);
          }}
        />
        <Btn
          kind="outline"
          label="Mostrar estado do SDK (getSdkState) no log"
          onPress={async () => {
            try {
              const st = await (await SFMCSdkModule.requestSdk()).getSdkState();
              appLog('SDK', JSON.stringify(st));
            } catch (e: any) {
              appLog('SDK', 'Erro: ' + (e?.message ?? e));
            }
          }}
        />
        <Btn kind="outline" label="Enviar eventos pendentes agora (flush)" onPress={async () => (await SFMCSdkModule.requestSdk()).flush()} />
        <Text style={{fontSize: 12, marginTop: 6}}>
          In-app messages são exibidas automaticamente pelo módulo nativo de In-App (@sfmc/react-native-iam)
          quando disparadas pela plataforma (ex.: ao abrir o app).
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
