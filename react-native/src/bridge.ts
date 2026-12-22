import {NativeModules, Platform} from 'react-native';
import MCModule from 'react-native-marketingcloudsdk';

// A tipagem do plugin é incompleta (inbox etc.); usa-se any para a API completa.
// eslint-disable-next-line @typescript-eslint/no-explicit-any
const MC: any = MCModule;
export {MC};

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

export type FirebaseSettings = {
  projectId: string;
  applicationId: string;
  apiKey: string;
  senderId: string;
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

export const DEFAULT_FIREBASE: FirebaseSettings = {
  projectId: '',
  applicationId: '',
  apiKey: '',
  senderId: '',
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
  firebase: Partial<FirebaseSettings>;
  applied: Partial<SdkSettings>;
  appliedFirebase: Partial<FirebaseSettings>;
  initMessage: string;
  sdkConfigured: boolean;
  firebaseReady: boolean;
  lastRegistration: string;
  importedAtBoot: boolean;
  packageName: string;
  androidApi: number;
  sdkVersion: string;
};

const Native = NativeModules.McBridge;

export async function getState(): Promise<NativeState> {
  return JSON.parse(await Native.getState());
}
export const saveSdk = (s: SdkSettings) => Native.saveSdk(JSON.stringify(s));
export const saveFirebase = (f: FirebaseSettings) =>
  Native.saveFirebase(JSON.stringify(f));
export const restartApp = () => Native.restartApp();
export const resetAll = () => Native.resetAll();
export const getFcmToken = (): Promise<string> => Native.getFcmToken();
export const syncRegistration = (): Promise<string> =>
  Native.syncRegistration();
export const requestNotificationPermission = (): Promise<string> =>
  Native.requestNotificationPermission();
export const hasNotificationPermission = (): Promise<boolean> =>
  Native.hasNotificationPermission();
export async function nativeLogs(): Promise<string[]> {
  return JSON.parse(await Native.getLogs());
}
export async function parseGoogleServices(
  text: string,
): Promise<FirebaseSettings | null> {
  const r = await Native.parseGoogleServices(text);
  return r ? JSON.parse(r) : null;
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
export function mergeFirebase(f: Partial<FirebaseSettings>): FirebaseSettings {
  return {...DEFAULT_FIREBASE, ...f};
}

/** Validações do SDK (o build() nativo lança exceção com valores inválidos). */
export function validateSdk(s: SdkSettings, f: FirebaseSettings): string[] {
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
  // Firebase só existe no Android (no iOS o push passa direto pelo APNs).
  if (Platform.OS === 'android' && (!f.projectId.trim() || !f.applicationId.trim() || !f.apiKey.trim() || !f.senderId.trim())) {
    errs.push('Firebase: preencha projectId, applicationId, apiKey e senderId (ou importe o google-services.json).');
  }
  return errs;
}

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
