import { Injectable, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import {
  Accommodation,
  DisplayedMessage,
  GuestPreferences,
  Language,
  RequestState,
} from './chat.models';
import { ChatApiClient } from './chat-api.client';
import { ChatSessionStore } from './chat-session.store';
import { safeErrorFromUnknown } from '../shared/safe-error';
import { DEFAULT_LANGUAGE, textFor } from '../shared/ui-text';

@Injectable({ providedIn: 'root' })
export class ChatStateService {
  private readonly api = inject(ChatApiClient);
  private readonly sessions = inject(ChatSessionStore);
  private session = this.sessions.current();
  private request?: Subscription;

  readonly messages = signal<DisplayedMessage[]>([]);
  readonly preferences = signal<GuestPreferences>({ language: DEFAULT_LANGUAGE });
  readonly requestState = signal<RequestState>({ status: 'idle' });
  readonly draft = signal('');
  readonly retryableInput = signal<string | undefined>(undefined);
  readonly sessionGeneration = signal(this.session.generation);
  readonly uiText = computed(() => textFor(this.preferences().language));

  setDraft(value: string): void {
    this.draft.set(value);
  }

  setLanguage(language: Language): void {
    this.preferences.update((current) => ({ ...current, language }));
  }

  setAccommodation(accommodation: Accommodation | undefined): void {
    this.preferences.update((current) => ({ ...current, accommodation }));
  }

  send(): void {
    if (this.requestState().status === 'loading') {
      return;
    }
    const message = this.draft().trim();
    if (message.length === 0 || message.length > 4000) {
      return;
    }

    const language = this.preferences().language;
    this.messages.update((items) => [
      ...items,
      { id: id(), role: 'guest', text: message, language },
    ]);
    this.draft.set('');
    this.retryableInput.set(undefined);
    this.performRequest(message, this.sessionGeneration(), this.preferences());
  }

  retry(): void {
    const message = this.retryableInput();
    if (!message || this.requestState().status === 'loading') {
      return;
    }
    this.performRequest(message, this.sessionGeneration(), this.preferences());
  }

  newConversation(): void {
    this.request?.unsubscribe();
    this.request = undefined;
    this.session = this.sessions.replace();
    this.sessionGeneration.set(this.session.generation);
    this.messages.set([]);
    this.retryableInput.set(undefined);
    this.draft.set('');
    this.requestState.set({ status: 'idle' });
  }

  validationMessage(): string | undefined {
    const value = this.draft().trim();
    if (value.length === 0 && this.draft().length > 0) {
      return this.uiText().blankMessage;
    }
    if (value.length > 4000) {
      return this.uiText().tooLong;
    }
    return undefined;
  }

  private performRequest(
    message: string,
    generation: number,
    preferences: GuestPreferences,
  ): void {
    this.requestState.set({ status: 'loading' });
    this.request = this.api.send(this.session.id, message, preferences).subscribe({
      next: (response) => {
        if (generation !== this.sessionGeneration()) {
          return;
        }
        this.messages.update((items) => [
          ...items,
          {
            id: id(),
            role: 'assistant',
            text: response.answer,
            language: preferences.language,
            sources: response.sources,
            grounded: response.grounded,
            fallback: response.fallback,
            confirmationRequired: response.confirmationRequired,
            privacyNotice: response.privacyNotice,
          },
        ]);
        this.retryableInput.set(undefined);
        this.requestState.set({ status: 'success' });
      },
      error: (error: unknown) => {
        if (generation !== this.sessionGeneration()) {
          return;
        }
        const safeError = safeErrorFromUnknown(error, preferences.language);
        this.retryableInput.set(message);
        this.draft.set(message);
        this.requestState.set({ status: 'failure', error: safeError });
      },
    });
  }
}

function id(): string {
  return `${Date.now()}-${Math.random().toString(36).slice(2)}`;
}
