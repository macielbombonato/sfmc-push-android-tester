import React, {useEffect, useRef, useState} from 'react';
import {Text} from 'react-native';
import {Btn, Field, KVEditor, Note, Screen, Section} from './ui';
import {
  DEFAULT_PROFILE,
  MC,
  Profile,
  appLog,
  loadProfile,
  loadSentTags,
  saveProfile,
  saveSentTags,
  syncRegistration,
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
      if (p.contactKey.trim()) {
        MC.setContactKey(p.contactKey.trim());
      }
      for (const a of attrs) {
        if (a.value) {
          MC.setAttribute(a.key, a.value);
        } else {
          MC.clearAttribute(a.key);
        }
      }
      const before = await loadSentTags();
      const now = p.tags;
      before.filter(t => !now.includes(t)).forEach(t => MC.removeTag(t));
      now.filter(t => !before.includes(t)).forEach(t => MC.addTag(t));
      await saveSentTags(now);
      // Reenvia o token FCM atual: garante que o registro leve o token certo.
      await syncRegistration().catch(e => appLog('Registro', 'Token FCM: ' + e.message));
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
