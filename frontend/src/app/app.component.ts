import { CommonModule } from '@angular/common';
import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Accommodation, Language } from './chat/chat.models';
import { ChatStateService } from './chat/chat-state.service';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent {
  readonly state = inject(ChatStateService);

  send(): void {
    this.state.send();
  }

  sendOnEnter(event: Event): void {
    if (!(event instanceof KeyboardEvent) || event.shiftKey) {
      return;
    }
    event.preventDefault();
    this.send();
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
}
