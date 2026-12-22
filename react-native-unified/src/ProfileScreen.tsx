import React, {useEffect, useRef, useState} from 'react';
import {Text} from 'react-native';
import {Btn, Field, KVEditor, Note, Screen, Section} from './ui';
import {
  DEFAULT_PROFILE,
  MarketingCloudSdkModule,
  SFMCSdkModule,
  Profile,
  appLog,
  loadProfile,
  loadSentTags,
  saveProfile,
  saveSentTags,
} from './bridge';

export default function ProfileScreen() {
  const [p, setP] = useState<Profile>(DEFAULT_PROFILE);
  const [loaded, setLoaded] = useState(false);
  const [tagText, setTagText] = useState('');
  const [result, setResult] = useState<{ok: boolean; text: string} | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  useEffect(() => {
    loadProfile().then(x => {
      setP(x);
      setTagText(x.tags.join(', '));
      setLoaded(true);
    });
  }, []);

  useEffect(() => {
    if (!loaded) {
      return;
    }
    if (timer.current) {
      clearTimeout(timer.current);
    }
    timer.current = setTimeout(() => saveProfile(p), 400);
    return () => {
      if (timer.current) {
        clearTimeout(timer.current);
      }
    };
  }, [p, loaded]);

  const setTags = (text: string) => {
    setTagText(text);
    setP({...p, tags: text.split(',').map(t => t.trim()).filter(Boolean)});
  };

  const send = async () => {
    try {
      const attrs = [...p.standard, ...p.custom]
        .map(a => ({key: a.key.trim(), value: a.value.trim()}))
        .filter(a => a.key);
      const core = await SFMCSdkModule.requestSdk();
      const mc = await MarketingCloudSdkModule.requestSdk();
      // Contact Key = profileId no SDK unificado.
      if (p.contactKey.trim()) {
        core.setProfileId(p.contactKey.trim());
      }
      for (const a of attrs) {
        if (a.value) {
          core.setAttribute(a.key, a.value);
        } else {
          core.clearAttribute(a.key);
        }
      }
      const before = await loadSentTags();
      const now = p.tags;
      const removed = before.filter(t => !now.includes(t));
      const added = now.filter(t => !before.includes(t));
      if (removed.length) {
        mc.removeTags(removed);
      }
      if (added.length) {
        mc.addTags(added);
      }
      await saveSentTags(now);
      appLog('Registro', `Enviado ao SDK: contactKey='${p.contactKey}', ${attrs.length} atributos, ${now.length} tags`);
      setResult({
        ok: true,
        text: 'Dados entregues ao SDK. O registro é enviado ao Marketing Cloud em segundo plano (até ~1 min). Acompanhe em Estado → "Último registro confirmado".',
      });
    } catch (e: any) {
      setResult({ok: false, text: 'Falha: ' + (e?.message ?? e)});
    }
  };

  return (
    <Screen>
      <Section title="Cliente / Contato">
        <Field label="Subscriber Key / Contact Key" value={p.contactKey} onChange={v => setP({...p, contactKey: v})} />
        <Text style={{marginBottom: 6}}>Campos padrão</Text>
        <KVEditor lockKeys items={p.standard} onChange={standard => setP({...p, standard})} />
      </Section>
      <Section title="Campos customizados">
        <KVEditor items={p.custom} keyLabel="Campo" valueLabel="Valor" onChange={custom => setP({...p, custom})} />
      </Section>
      <Section title="Tags">
        <Field label="Tags (separadas por vírgula)" value={tagText} onChange={setTags} />
      </Section>
      <Btn label="Enviar registro ao Marketing Cloud" onPress={send} />
      {result && <Note tone={result.ok ? 'ok' : 'err'} text={result.text} />}
    </Screen>
  );
}
