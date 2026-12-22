import React, {useCallback, useEffect, useRef, useState} from 'react';
import {Text} from 'react-native';
import type {InboxApi, InboxMessage} from '@sfmc/react-native-inbox';
import {Btn, Info, Note, Screen, Section} from './ui';
import {InboxModule, appLog} from './bridge';

export default function InboxScreen() {
  const [msgs, setMsgs] = useState<InboxMessage[]>([]);
  const [counts, setCounts] = useState('');
  const [err, setErr] = useState('');
  const api = useRef<InboxApi | null>(null);

  const load = useCallback(async () => {
    try {
      setErr('');
      const inbox = api.current ?? (api.current = await InboxModule.requestSdk());
      const all = (await inbox.getAllMessages()) ?? [];
      setMsgs(all.filter(m => !m.deleted));
      const [t, r, u] = await Promise.all([
        inbox.getMessageCount(),
        inbox.getReadMessageCount(),
        inbox.getUnreadMessageCount(),
      ]);
      setCounts(`total ${t} · lidas ${r} · não lidas ${u}`);
    } catch (e: any) {
      setErr('Inbox indisponível (SDK não iniciado ou inbox desabilitado): ' + (e?.message ?? e));
    }
  }, []);

  useEffect(() => {
    load();
    let unregister: (() => void) | undefined;
    (async () => {
      try {
        const inbox = await InboxModule.requestSdk();
        // O plugin emite 'sfmc_inbox_response' quando o conjunto de mensagens muda.
        inbox.registerInboxResponseListener();
        const sub = InboxModule.getEmitter().addListener('sfmc_inbox_response', () => {
          appLog('Inbox', 'Mensagens atualizadas');
          load();
        });
        unregister = () => {
          sub.remove();
          inbox.unregisterInboxResponseListener();
        };
      } catch {}
    })();
    return () => unregister?.();
  }, [load]);

  const act = (f: (i: InboxApi) => unknown) => async () => {
    try {
      const inbox = api.current ?? (api.current = await InboxModule.requestSdk());
      await f(inbox);
    } catch (e: any) {
      setErr(String(e?.message ?? e));
    }
    setTimeout(load, 800);
  };

  return (
    <Screen>
      {err ? <Note tone="err" text={err} /> : null}
      <Info label="Contagem" value={counts} />
      <Btn label="Atualizar do servidor (máx. 1x/min)" onPress={act(i => i.refreshInbox())} />
      <Btn kind="outline" label="Recarregar lista local" onPress={load} />
      <Btn kind="outline" label="Marcar todas como lidas" onPress={act(i => i.markAllMessagesRead())} />
      <Btn kind="danger" label="Excluir todas" onPress={act(i => i.markAllMessagesDeleted())} />
      {msgs.length === 0 && <Text style={{margin: 12}}>Nenhuma mensagem na inbox.</Text>}
      {msgs.map(m => (
        <Section key={m.id} title={(m.read ? '' : '● ') + (m.subject || m.id)}>
          <Info label="Subject" value={m.subject} />
          <Info label="Mensagem" value={m.message} />
          <Info label="Ação" value={m.action ? `${m.action.type} ${m.action.value ?? ''}` : ''} />
          <Info label="Enviada" value={m.sendDateUtc} />
          <Info label="Custom keys" value={m.customKeys ? JSON.stringify(m.customKeys) : ''} />
          <Btn kind="outline" label="Marcar como lida" onPress={act(i => i.markMessageRead(m.id))} />
          <Btn kind="outline" label="Excluir" onPress={act(i => i.markMessageDeleted(m.id))} />
        </Section>
      ))}
    </Screen>
  );
}
