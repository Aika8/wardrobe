import { Platform } from 'react-native';
import { defaultApiUrl } from './apiUrl.ts';

// Where the server is. The client never holds a model key (CLAUDE.md): it only talks to our own server.
export const API_URL: string = defaultApiUrl(Platform.OS, process.env.EXPO_PUBLIC_API_URL);
