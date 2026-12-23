import React from 'react';
import {
  ScrollView,
  StyleSheet,
  Switch,
  Text,
  TextInput,
  TouchableOpacity,
  View,
} from 'react-native';

// Identidade visual Salesforce (Lightning Design System)
export const colors = {
  primary: '#0176d3', // azul da marca
  navy: '#032d60', // cabeçalho
  accent: '#fe9339', // laranja Marketing Cloud
  bg: '#f3f3f3',
  card: '#ffffff',
  text: '#181818',
  muted: '#5c5c5c',
  ok: '#2e844a',
  warn: '#8a4a00',
  err: '#ba0517',
  border: '#c9c9c9',
};

export function Screen({children}: {children: React.ReactNode}) {
  return (
    <ScrollView
      style={s.screen}
      contentContainerStyle={s.screenContent}
      keyboardShouldPersistTaps="handled">
      {children}
    </ScrollView>
  );
}

export function Section({
  title,
  children,
}: {
  title: string;
  children: React.ReactNode;
}) {
  return (
    <View style={s.card}>
      <Text style={s.cardTitle}>{title}</Text>
      {children}
    </View>
  );
}

export function Info({
  label,
  value,
  tone,
}: {
  label: string;
  value?: string | number | boolean | null;
  tone?: 'ok' | 'warn' | 'err';
}) {
  const v =
    value === undefined || value === null || value === ''
      ? '—'
      : typeof value === 'boolean'
      ? value
        ? 'sim'
        : 'não'
      : String(value);
  const color = tone ? colors[tone] : colors.text;
  return (
    <View style={s.infoRow}>
      <Text style={s.infoLabel}>{label}</Text>
      <Text selectable style={[s.infoValue, {color}]}>
        {v}
      </Text>
    </View>
  );
}

export function Field({
  label,
  value,
  onChange,
  secret,
  placeholder,
  multiline,
  keyboard,
}: {
  label: string;
  value: string;
  onChange: (v: string) => void;
  secret?: boolean;
  placeholder?: string;
  multiline?: boolean;
  keyboard?: 'default' | 'url' | 'email-address';
}) {
  return (
    <View style={s.fieldWrap}>
      <Text style={s.fieldLabel}>{label}</Text>
      <TextInput
        style={[s.input, multiline && {height: 110, textAlignVertical: 'top'}]}
        value={value}
        onChangeText={onChange}
        secureTextEntry={secret}
        placeholder={placeholder}
        placeholderTextColor="#9aa5b1"
        autoCapitalize="none"
        autoCorrect={false}
        multiline={multiline}
        keyboardType={keyboard ?? 'default'}
      />
    </View>
  );
}

export function Toggle({
  label,
  value,
  onChange,
  hint,
}: {
  label: string;
  value: boolean;
  onChange: (v: boolean) => void;
  hint?: string;
}) {
  return (
    <View style={s.toggleRow}>
      <View style={{flex: 1, paddingRight: 8}}>
        <Text style={s.toggleLabel}>{label}</Text>
        {hint ? <Text style={s.hint}>{hint}</Text> : null}
      </View>
      <Switch value={value} onValueChange={onChange} />
    </View>
  );
}

export function Btn({
  label,
  onPress,
  kind = 'primary',
  disabled,
}: {
  label: string;
  onPress: () => void;
  kind?: 'primary' | 'outline' | 'danger';
  disabled?: boolean;
}) {
  const bg =
    kind === 'primary'
      ? colors.primary
      : kind === 'danger'
      ? colors.err
      : 'transparent';
  const fg = kind === 'outline' ? colors.primary : '#fff';
  return (
    <TouchableOpacity
      disabled={disabled}
      onPress={onPress}
      style={[
        s.btn,
        {backgroundColor: bg, borderColor: kind === 'outline' ? colors.primary : bg},
        disabled && {opacity: 0.5},
      ]}>
      <Text style={[s.btnText, {color: fg}]}>{label}</Text>
    </TouchableOpacity>
  );
}

export function Note({
  text,
  tone = 'warn',
}: {
  text: string;
  tone?: 'ok' | 'warn' | 'err';
}) {
  return (
    <View style={[s.note, {borderColor: colors[tone]}]}>
      <Text style={{color: colors[tone]}}>{text}</Text>
    </View>
  );
}

/** Lista editável de pares chave/valor. */
export function KVEditor({
  items,
  onChange,
  keyLabel = 'Campo',
  valueLabel = 'Valor',
  lockKeys,
}: {
  items: {key: string; value: string}[];
  onChange: (v: {key: string; value: string}[]) => void;
  keyLabel?: string;
  valueLabel?: string;
  lockKeys?: boolean;
}) {
  return (
    <View>
      {items.map((it, i) => (
        <View key={i} style={s.kvRow}>
          <View style={{flex: 1}}>
            {lockKeys ? (
              <Text style={s.fieldLabel}>{it.key}</Text>
            ) : (
              <TextInput
                style={s.input}
                placeholder={keyLabel}
                placeholderTextColor="#9aa5b1"
                autoCapitalize="none"
                value={it.key}
                onChangeText={k =>
                  onChange(items.map((x, j) => (j === i ? {...x, key: k} : x)))
                }
              />
            )}
            <TextInput
              style={[s.input, {marginTop: 4}]}
              placeholder={valueLabel}
              placeholderTextColor="#9aa5b1"
              autoCapitalize="none"
              value={it.value}
              onChangeText={v =>
                onChange(items.map((x, j) => (j === i ? {...x, value: v} : x)))
              }
            />
          </View>
          {!lockKeys && (
            <TouchableOpacity
              onPress={() => onChange(items.filter((_, j) => j !== i))}
              style={s.kvDel}>
              <Text style={{color: colors.err, fontSize: 18}}>✕</Text>
            </TouchableOpacity>
          )}
        </View>
      ))}
      {!lockKeys && (
        <Btn
          kind="outline"
          label="+ Adicionar"
          onPress={() => onChange([...items, {key: '', value: ''}])}
        />
      )}
    </View>
  );
}

const s = StyleSheet.create({
  screen: {flex: 1, backgroundColor: colors.bg},
  screenContent: {padding: 12, paddingBottom: 32},
  card: {
    backgroundColor: colors.card,
    borderRadius: 10,
    padding: 12,
    marginBottom: 12,
    borderWidth: StyleSheet.hairlineWidth,
    borderColor: colors.border,
  },
  cardTitle: {fontSize: 16, fontWeight: '700', color: colors.primary, marginBottom: 8},
  infoRow: {paddingVertical: 4},
  infoLabel: {fontSize: 12, color: colors.muted},
  infoValue: {fontSize: 14},
  fieldWrap: {marginBottom: 10},
  fieldLabel: {fontSize: 12, color: colors.muted, marginBottom: 2, fontWeight: '600'},
  input: {
    borderWidth: 1,
    borderColor: colors.border,
    borderRadius: 8,
    paddingHorizontal: 10,
    paddingVertical: 8,
    color: colors.text,
    backgroundColor: '#fff',
  },
  toggleRow: {flexDirection: 'row', alignItems: 'center', paddingVertical: 6},
  toggleLabel: {fontSize: 14, color: colors.text},
  hint: {fontSize: 11, color: colors.muted},
  btn: {
    borderWidth: 1,
    borderRadius: 8,
    paddingVertical: 10,
    paddingHorizontal: 14,
    alignItems: 'center',
    marginVertical: 4,
  },
  btnText: {fontWeight: '700'},
  note: {borderWidth: 1, borderRadius: 8, padding: 10, marginBottom: 10},
  kvRow: {flexDirection: 'row', alignItems: 'center', marginBottom: 8},
  kvDel: {padding: 10},
});
