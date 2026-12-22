import React, {useEffect, useState} from 'react';
import {StatusBar, StyleSheet, Text, TouchableOpacity, View} from 'react-native';
import {SafeAreaProvider, SafeAreaView} from 'react-native-safe-area-context';
import StatusScreen from './src/StatusScreen';
import SdkConfigScreen from './src/SdkConfigScreen';
import ProfileScreen from './src/ProfileScreen';
import InboxScreen from './src/InboxScreen';
import ToolsScreen from './src/ToolsScreen';
import {colors} from './src/ui';
import {startRegistrationListener} from './src/registration';

const TABS = [
  {key: 'status', label: 'Estado', Comp: StatusScreen},
  {key: 'sdk', label: 'SDK', Comp: SdkConfigScreen},
  {key: 'profile', label: 'Cliente', Comp: ProfileScreen},
  {key: 'inbox', label: 'Inbox', Comp: InboxScreen},
  {key: 'tools', label: 'Recursos', Comp: ToolsScreen},
];

export default function App() {
  const [tab, setTab] = useState('status');
  useEffect(() => {
    startRegistrationListener();
  }, []);
  const Current = TABS.find(t => t.key === tab)!.Comp;
  return (
    <SafeAreaProvider>
      <SafeAreaView style={s.root} edges={['top', 'bottom']}>
        <StatusBar barStyle="light-content" backgroundColor={colors.primary} />
        <View style={s.header}>
          <Text style={s.title}>MC Push Tester (RN unificado)</Text>
        </View>
        <View style={{flex: 1}}>
          <Current />
        </View>
        <View style={s.bar}>
          {TABS.map(t => (
            <TouchableOpacity key={t.key} style={s.tab} onPress={() => setTab(t.key)}>
              <Text style={[s.tabText, tab === t.key && s.tabActive]}>{t.label}</Text>
            </TouchableOpacity>
          ))}
        </View>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

const s = StyleSheet.create({
  root: {flex: 1, backgroundColor: colors.primary},
  header: {backgroundColor: colors.primary, padding: 12},
  title: {color: '#fff', fontSize: 18, fontWeight: '700'},
  bar: {flexDirection: 'row', backgroundColor: '#fff', borderTopWidth: 1, borderColor: colors.border},
  tab: {flex: 1, alignItems: 'center', paddingVertical: 14},
  tabText: {color: colors.muted, fontWeight: '600'},
  tabActive: {color: colors.primary, textDecorationLine: 'underline'},
});
