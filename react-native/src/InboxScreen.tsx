import React, {useCallback, useEffect, useState} from 'react';
import {DeviceEventEmitter, Text} from 'react-native';
import {Btn, Info, Note, Screen, Section} from './ui';
import {MC, appLog} from './bridge';

type Msg = {
  id: string;
  subject?: string;
  title?: string;
  alert?: string;
  read?: boolean;
  deleted?: boolean;
  url?: string;
  sendDateUtc?: string;
  keys?: Record<string, string>;
};

export default function InboxScreen() {
  const [msgs, setMsgs] = useState<Msg[]>([]);
  const [counts, setCounts] = useState('');
  const [err, setErr] = useState('');

  const load = useCallback(async () => {
    try {
      setErr('');
      const all: Msg[] = (await MC.getMessages()) ?? [];
      setMsgs(all.filter(m => !m.deleted));
      const [t, r, u] = await Promise.all([
        MC.getMessageCount(),
        MC.getReadMessageCount(),
        MC.getUnreadMessageCount(),
      ]);
      setCounts(`total ${t} · lidas ${r} · não lidas ${u}`);
    } catch (e: any) {
      setErr('Inbox indisponível (SDK não iniciado ou inbox desabilitado): ' + (e?.message ?? e));
    }
  }, []);

  useEffect(() => {
    load();
    try {
      MC.registerInboxResponseListener();
    } catch {}
    const sub = DeviceEventEmitter.addListener('onInboxMessagesChanged', (m: Msg[]) => {
      appLog('Inbox', `Atualizada: ${m?.length ?? 0} mensagens`);
      setMsgs((m ?? []).filter(x => !x.deleted));
    });
    return () => {
      sub.remove();
      try {
        MC.unregisterInboxResponseListener();
      } catch {}
    };
  }, [load]);

  return (
    <Screen>
      {err ? <Note tone="err" text={err} /> : null}
      <Info label="Contagem" value={counts} />
      <Btn label="Atualizar do servidor (máx. 1x/min)" onPress={() => { MC.refreshInbox(); setTimeout(load, 1500); }} />
      <Btn kind="outline" label="Recarregar lista local" onPress={load} />
      <Btn kind="outline" label="Marcar todas como lidas" onPress={() => { MC.markAllMessagesRead(); setTimeout(load, 500); }} />
      <Btn kind="danger" label="Excluir todas" onPress={() => { MC.markAllMessagesDeleted(); setTimeout(load, 500); }} />
      {msgs.length === 0 && <Text style={{margin: 12}}>Nenhuma mensagem na inbox.</Text>}
      {msgs.map(m => (
        <Section key={m.id} title={(m.read ? '' : '● ') + (m.title || m.subject || m.id)}>
          <Info label="Subject" value={m.subject} />
          <Info label="Alert" value={m.alert} />
          <Info label="URL" value={m.url} />
          <Info label="Enviada" value={m.sendDateUtc} />
          <Info label="Custom keys" value={m.keys ? JSON.stringify(m.keys) : ''} />
          <Btn kind="outline" label="Marcar como lida" onPress={() => { MC.setMessageRead(m.id); setTimeout(load, 500); }} />
          <Btn kind="outline" label="Excluir" onPress={() => { MC.deleteMessage(m.id); setTimeout(load, 500); }} />
        </Section>
      ))}
    </Screen>
  );
}
