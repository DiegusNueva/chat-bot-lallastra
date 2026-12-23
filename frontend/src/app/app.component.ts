import { CommonModule } from '@angular/common';
import {
  AfterViewChecked,
  Component,
  ElementRef,
  effect,
  HostListener,
  ViewChild,
  inject,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Accommodation, Language, PrivacyNotice, RequestState } from './chat/chat.models';
import { ChatStateService } from './chat/chat-state.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent implements AfterViewChecked {
  readonly state = inject(ChatStateService);
  @ViewChild('messageInput') private messageInput?: ElementRef<HTMLTextAreaElement>;
  showScrollToTop = false;
  private renderedMessageCount = 0;
  private previousRequestStatus: RequestState['status'] = 'idle';

  constructor() {
    effect(() => {
      const requestStatus = this.state.requestState().status;
      if (this.previousRequestStatus === 'loading' && requestStatus !== 'loading') {
        setTimeout(() => this.focusMessageInput());
      }
      this.previousRequestStatus = requestStatus;
    });
  }

  ngAfterViewChecked(): void {
    const messageCount = this.state.messages().length;
    if (messageCount === this.renderedMessageCount) {
      return;
    }

    this.renderedMessageCount = messageCount;
    if (messageCount > 0) {
      queueMicrotask(() => this.scrollToBottom());
    }
  }

  send(): void {
    this.state.send();
    if (this.state.requestState().status !== 'loading') {
      this.focusMessageInput();
    }
  }

  sendOnEnter(event: Event): void {
    if (!(event instanceof KeyboardEvent) || event.shiftKey) {
      return;
    }
    event.preventDefault();
    this.send();
  }

  @HostListener('window:scroll')
  onWindowScroll(): void {
    this.showScrollToTop = window.scrollY > 240;
  }

  scrollToTop(): void {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  selectLanguage(language: string): void {
    this.state.setLanguage(language as Language);
  }

  selectAccommodation(accommodation: string): void {
    this.state.setAccommodation(
      accommodation === 'hotel-rural' || accommodation === 'apartamentos'
        ? (accommodation as Accommodation)
        : undefined,
    );
  }

  get errorMessage(): string | undefined {
    const request = this.state.requestState();
    return request.status === 'failure' ? request.error.message : undefined;
  }

  get isLoading(): boolean {
    return this.state.requestState().status === 'loading';
  }

  get hasMessages(): boolean {
    return this.state.messages().length > 0;
  }

  get conversationPrivacyNotice(): PrivacyNotice | undefined {
    const notice = this.state.messages().find((message) => message.privacyNotice)?.privacyNotice;
    if (!notice) {
      return undefined;
    }

    return {
      ...notice,
      text: privacyTextForLanguage(notice.text, this.state.preferences().language),
    };
  }

  private scrollToBottom(): void {
    const documentHeight = Math.max(
      document.body.scrollHeight,
      document.documentElement.scrollHeight,
    );
    window.scrollTo({ top: documentHeight, behavior: 'smooth' });
  }

  private focusMessageInput(): void {
    const input = this.messageInput?.nativeElement;
    if (input && !input.disabled) {
      input.focus();
    }
  }
}

function privacyTextForLanguage(text: string, language: Language): string {
  const englishStart = text.indexOf('We keep only');
  if (englishStart <= 0) {
    return text;
  }

  return language === 'en' ? text.slice(englishStart).trim() : text.slice(0, englishStart).trim();
}
