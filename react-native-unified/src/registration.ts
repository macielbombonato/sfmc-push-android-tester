import {MarketingCloudSdkModule, appLog, getState} from './bridge';

// Último registro confirmado pelo Marketing Cloud (evento do plugin: setRegistrationCallback).
let last = '';
const subs = new Set<() => void>();
let started = false;

export const lastRegistration = () => last;
export function onRegistration(l: () => void) {
  subs.add(l);
  return () => {
    subs.delete(l);
  };
}

/** Liga o callback de registro uma vez (só se o SDK nativo estiver configurado). */
export async function startRegistrationListener() {
  if (started) {
    return;
  }
  try {
    if (!(await getState()).sdkConfigured) {
      return;
    }
    started = true;
    const api = await MarketingCloudSdkModule.requestSdk();
    MarketingCloudSdkModule.getEmitter().addListener(
      'sfmc_mc_registration',
      (r: any) => {
        last = `${new Date().toLocaleString()} — deviceId=${r?.deviceId} sdk=${r?.sdkVersion}`;
        appLog('Registro', 'Marketing Cloud confirmou o registro: ' + last);
        subs.forEach(s => s());
      },
    );
    api.setRegistrationCallback();
  } catch (e: any) {
    started = false;
    appLog('Registro', 'Falha ao ligar o callback: ' + (e?.message ?? e));
  }
}
