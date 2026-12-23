import { Injectable } from '@angular/core';
import { ConversationSession } from './chat.models';

const STORAGE_KEY = 'llastra_chat_session_id';

@Injectable({ providedIn: 'root' })
export class ChatSessionStore {
  private generation = 0;

  current(): ConversationSession {
    const stored = this.read();
    if (stored) {
      return { id: stored, generation: this.generation, persisted: true };
    }
    return this.create();
  }

  replace(): ConversationSession {
    this.generation += 1;
    return this.create();
  }

  private create(): ConversationSession {
    const id = createId();
    let persisted = false;
    try {
      localStorage.setItem(STORAGE_KEY, id);
      persisted = localStorage.getItem(STORAGE_KEY) === id;
    } catch {
      persisted = false;
    }
    return { id, generation: this.generation, persisted };
  }

  private read(): string | undefined {
    try {
      const value = localStorage.getItem(STORAGE_KEY);
      return value && isUuidShaped(value) ? value : undefined;
    } catch {
      return undefined;
    }
  }
}

function createId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (character) => {
    const random = Math.random() * 16;
    const value = character === 'x' ? random : (random & 0x3) | 0x8;
    return Math.floor(value).toString(16);
  });
}

function isUuidShaped(value: string): boolean {
  return /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value);
}
