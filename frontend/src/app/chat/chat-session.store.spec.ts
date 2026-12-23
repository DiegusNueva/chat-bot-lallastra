import { TestBed } from '@angular/core/testing';
import { ChatSessionStore } from './chat-session.store';

describe('ChatSessionStore', () => {
  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({ providers: [ChatSessionStore] });
  });

  it('persists and reuses only a UUID-shaped session id', () => {
    const first = TestBed.inject(ChatSessionStore).current();
    const second = TestBed.inject(ChatSessionStore).current();

    expect(first.id).toBe(second.id);
    expect(first.persisted).toBe(true);
    expect(Object.keys(localStorage)).toEqual(['llastra_chat_session_id']);
  });

  it('replaces a corrupted stored value', () => {
    localStorage.setItem('llastra_chat_session_id', 'not-a-session');
    const session = TestBed.inject(ChatSessionStore).current();

    expect(session.id).not.toBe('not-a-session');
    expect(session.id).toMatch(/^[0-9a-f-]{36}$/i);
  });
});
