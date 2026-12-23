import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AppComponent } from './app.component';

describe('AppComponent', () => {
  let fixture: ComponentFixture<AppComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();
  });

  it('renders the conversation controls and accessible message input', () => {
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('textarea#message')).not.toBeNull();
    expect(element.querySelector('button[type="submit"]')).not.toBeNull();
    expect(element.querySelector('select')).not.toBeNull();
    expect(element.querySelector('button.secondary-button')?.textContent).toContain(
      'Nueva conversación',
    );
  });

  it('sends on Enter and keeps Shift+Enter available for new lines', () => {
    const component = fixture.componentInstance;
    const send = vi.spyOn(component, 'send');
    const textarea = fixture.nativeElement.querySelector('textarea#message') as HTMLTextAreaElement;

    const enter = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true });
    textarea.dispatchEvent(enter);

    expect(send).toHaveBeenCalledOnce();
    expect(enter.defaultPrevented).toBe(true);

    const shiftEnter = new KeyboardEvent('keydown', {
      key: 'Enter',
      shiftKey: true,
      bubbles: true,
      cancelable: true,
    });
    textarea.dispatchEvent(shiftEnter);

    expect(send).toHaveBeenCalledOnce();
    expect(shiftEnter.defaultPrevented).toBe(false);
  });

  it('shows a back-to-top button after scrolling and scrolls to the top when clicked', () => {
    const component = fixture.componentInstance;
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);

    Object.defineProperty(window, 'scrollY', { configurable: true, value: 300 });
    component.onWindowScroll();
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      '.scroll-top-button',
    ) as HTMLButtonElement | null;
    expect(button).not.toBeNull();
    expect(button?.getAttribute('aria-label')).toBe('Volver al comienzo');

    button?.click();

    expect(scrollTo).toHaveBeenCalledWith({ top: 0, behavior: 'smooth' });
    scrollTo.mockRestore();
  });

  it('scrolls to the latest message when the conversation grows', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);

    fixture.componentInstance.state.messages.set([
      { id: 'message-1', role: 'guest', text: 'Hola', language: 'es' },
    ]);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(scrollTo).toHaveBeenCalledWith({
      top: expect.any(Number),
      behavior: 'smooth',
    });
    scrollTo.mockRestore();
  });
});
