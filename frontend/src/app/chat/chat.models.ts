export type Language = 'es' | 'en';
export type Accommodation = 'hotel-rural' | 'apartamentos';
export type MessageRole = 'guest' | 'assistant' | 'error';

export interface GuestPreferences {
  language: Language;
  accommodation?: Accommodation;
}

export interface ConversationSession {
  id: string;
  generation: number;
  persisted: boolean;
}

export interface SourceAttribution {
  type?: string;
  label: string;
  reference?: string;
}

export interface PrivacyNotice {
  text: string;
  version: string;
  url?: string;
}

export interface ChatRequest {
  sessionId: string;
  message: string;
  accommodation?: Accommodation;
}

export interface ChatResponse {
  answer: string;
  sources?: SourceAttribution[];
  grounded?: boolean;
  fallback?: boolean;
  confirmationRequired?: boolean;
  privacyNotice?: PrivacyNotice;
}

export interface DisplayedMessage {
  id: string;
  role: MessageRole;
  text: string;
  language: Language;
  sources?: SourceAttribution[];
  grounded?: boolean;
  fallback?: boolean;
  confirmationRequired?: boolean;
  privacyNotice?: PrivacyNotice;
}

export type RequestState =
  | { status: 'idle' }
  | { status: 'loading' }
  | { status: 'success' }
  | { status: 'failure'; error: BackendError };

export interface BackendError {
  status?: number;
  message: string;
  retryable: boolean;
}
