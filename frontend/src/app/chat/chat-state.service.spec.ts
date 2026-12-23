import { TestBed } from '@angular/core/testing';
import { Observable, Subject, of, throwError } from 'rxjs';
import { ChatApiClient } from './chat-api.client';
import { ChatStateService } from './chat-state.service';
import { ChatResponse, GuestPreferences } from './chat.models';

describe('ChatStateService', () => {
  let state: ChatStateService;
  let send: (sessionId: string, message: string, preferences: GuestPreferences) => Observable<ChatResponse>;

  beforeEach(() => {
    send = () => of({ answer: 'Respuesta', sources: [], grounded: true, fallback: false });
    TestBed.configureTestingModule({
      providers: [
        ChatStateService,
        { provide: ChatApiClient, useValue: { send: (...args: Parameters<ChatApiClient['send']>) => send(...args) } },
      ],
    });
    state = TestBed.inject(ChatStateService);
  });

  it('prevents duplicate sends while a request is active', () => {
    const pending = new Subject<ChatResponse>();
    let calls = 0;
    send = () => {
      calls += 1;
      return pending;
    };

    state.setDraft('Pregunta');
    state.send();
    state.send();

    expect(calls).toBe(1);
    expect(state.requestState().status).toBe('loading');
    pending.next({ answer: 'Respuesta', sources: [] });
    pending.complete();
    expect(state.messages().map((message) => message.role)).toEqual(['guest', 'assistant']);
  });

  it('preserves failed input and retries only when explicitly requested', () => {
    let calls = 0;
    send = () => {
      calls += 1;
      return throwError(() => new Error('backend failure'));
    };

    state.setDraft('Reintentar esta pregunta');
    state.send();

    expect(calls).toBe(1);
    expect(state.draft()).toBe('Reintentar esta pregunta');
    expect(state.requestState().status).toBe('failure');

    state.retry();
    expect(calls).toBe(2);
  });

  it('ignores a response from the previous conversation generation', () => {
    const pending = new Subject<ChatResponse>();
    send = () => pending;

    state.setDraft('Pregunta antigua');
    state.send();
    state.newConversation();
    pending.next({ answer: 'Respuesta antigua', sources: [] });

    expect(state.messages()).toEqual([]);
    expect(state.requestState().status).toBe('idle');
  });
});
