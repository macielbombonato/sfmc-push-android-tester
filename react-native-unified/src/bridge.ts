import {NativeModules, Platform} from 'react-native';
import {SFMCSdkModule} from '@sfmc/react-native-sfmc-core';
import {MarketingCloudSdkModule} from '@sfmc/react-native-marketingcloudsdk';
import {PushModule} from '@sfmc/react-native-push';
import {InboxModule} from '@sfmc/react-native-inbox';

// Plugin unificado (v2): cada módulo expõe `requestSdk()`, que só resolve depois que o SDK
// nativo foi configurado (no Application.onCreate / AppDelegate). Se o SDK não foi
// configurado, a promise NÃO resolve — por isso a UI só chama estas funções com sdkConfigured.
// Docs: https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/unified-react-native-setup.html
export {SFMCSdkModule, MarketingCloudSdkModule, PushModule, InboxModule};

export type SdkSettings = {
  appId: string;
  accessToken: string;
  mid: string;
  serverUrl: string;
  inboxEnabled: boolean;
  analyticsEnabled: boolean;
  piAnalyticsEnabled: boolean;
  delayRegistrationUntilContactKeyIsSet: boolean;
  markInboxReadOnNotificationOpen: boolean;
};

export type KV = {key: string; value: string};

export type Profile = {
  contactKey: string;
  standard: KV[];
  custom: KV[];
  tags: string[];
};

export const DEFAULT_SDK: SdkSettings = {
  appId: '',
  accessToken: '',
  mid: '',
  serverUrl: '',
  inboxEnabled: true,
  analyticsEnabled: true,
  piAnalyticsEnabled: false,
  delayRegistrationUntilContactKeyIsSet: true,
  markInboxReadOnNotificationOpen: true,
};

export const DEFAULT_PROFILE: Profile = {
  contactKey: '',
  standard: [
    {key: 'FirstName', value: ''},
    {key: 'LastName', value: ''},
    {key: 'EmailAddress', value: ''},
  ],
  custom: [],
  tags: [],
};

export type NativeState = {
  sdk: Partial<SdkSettings>;
  applied: Partial<SdkSettings>;
  initMessage: string;
  sdkConfigured: boolean;
  firebaseReady?: boolean;
  senderId?: string;
  importedAtBoot: boolean;
  packageName: string;
  platformVersion: string;
};

const Native = NativeModules.McBridge;

export async function getState(): Promise<NativeState> {
  return JSON.parse(await Native.getState());
}
export const saveSdk = (s: SdkSettings) => Native.saveSdk(JSON.stringify(s));
export const restartApp = () => Native.restartApp();
export const resetAll = () => Native.resetAll();
export const requestNotificationPermission = (): Promise<string> =>
  Native.requestNotificationPermission();
export const hasNotificationPermission = (): Promise<boolean> =>
  Native.hasNotificationPermission();
export async function nativeLogs(): Promise<string[]> {
  return JSON.parse(await Native.getLogs());
}

async function getJson<T>(key: string, fallback: T): Promise<T> {
  try {
    const raw = await Native.getItem(key);
    return raw ? {...fallback, ...JSON.parse(raw)} : fallback;
  } catch {
    return fallback;
  }
}
export const loadProfile = () => getJson<Profile>('profile', DEFAULT_PROFILE);
export const saveProfile = (p: Profile) =>
  Native.setItem('profile', JSON.stringify(p));
export async function loadSentTags(): Promise<string[]> {
  try {
    const raw = await Native.getItem('sentTags');
    return raw ? JSON.parse(raw) : [];
  } catch {
    return [];
  }
}
export const saveSentTags = (t: string[]) =>
  Native.setItem('sentTags', JSON.stringify(t));

export function mergeSdk(s: Partial<SdkSettings>): SdkSettings {
  return {...DEFAULT_SDK, ...s};
}

/** Validações do SDK (o build() nativo lança exceção com valores inválidos). */
export function validateSdk(s: SdkSettings): string[] {
  const errs: string[] = [];
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(s.appId.trim())) {
    errs.push('App ID deve ser um UUID (ex.: 3f2b8c1e-5a4d-4b6e-9c7a-1d2e3f4a5b6c).');
  }
  if (s.accessToken.trim().length !== 24) {
    errs.push(`Access Token deve ter exatamente 24 caracteres (tem ${s.accessToken.trim().length}).`);
  }
  if (!/^https:\/\/\S+$/i.test(s.serverUrl.trim())) {
    errs.push('Server URL deve começar com https://');
  }
  return errs;
}

export const isAndroid = Platform.OS === 'android';

// ---- Log em memória (JS) ----
type Listener = () => void;
const logLines: string[] = [];
const listeners = new Set<Listener>();
export function appLog(tag: string, msg: string) {
  const t = new Date().toTimeString().slice(0, 8);
  logLines.push(`${t} [${tag}] ${msg}`);
  if (logLines.length > 300) {
    logLines.shift();
  }
  listeners.forEach(l => l());
}
export const getJsLogs = () => [...logLines];
export const clearJsLogs = () => {
  logLines.length = 0;
  listeners.forEach(l => l());
};
export function subscribeLogs(l: Listener) {
  listeners.add(l);
  return () => {
    listeners.delete(l);
  };
}
