// Where the server is when nothing says otherwise. Pure: no React Native import, so `node --test` can load it.
// An Android emulator sees the host machine as 10.0.2.2; its own localhost is the emulator itself.
export function defaultApiUrl(os: string, envUrl: string | undefined): string {
  if (typeof envUrl === 'string' && envUrl !== '') return envUrl;
  return os === 'android' ? 'http://10.0.2.2:8080' : 'http://localhost:8080';
}
