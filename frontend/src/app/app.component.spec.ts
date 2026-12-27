import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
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

  it('renders the accessible brand logo and LinkedIn credit in the footer', () => {
    const element = fixture.nativeElement as HTMLElement;
    const logo = element.querySelector('img.brand-logo');
    const developerLink = element.querySelector('.site-footer a');

    expect(logo?.getAttribute('src')).toBe('logo-lallastra.png');
    expect(logo?.getAttribute('alt')).toBe('La Llastra');
    expect(developerLink?.textContent).toContain('Diego Alonso Molina');
    expect(developerLink?.getAttribute('href')).toBe('https://www.linkedin.com/in/dalonmol/');
    expect(developerLink?.getAttribute('target')).toBe('_blank');
    expect(developerLink?.getAttribute('rel')).toContain('noopener');
  });

  it('sends on Enter and keeps Shift+Enter available for new lines', () => {
    const component = fixture.componentInstance;
    const send = vi.spyOn(component.state, 'send').mockImplementation(() => undefined);
    component.state.setDraft('Hola');
    const textarea = fixture.nativeElement.querySelector('textarea#message') as HTMLTextAreaElement;
    textarea.focus();

    const enter = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true });
    textarea.dispatchEvent(enter);

    expect(send).toHaveBeenCalledOnce();
    expect(enter.defaultPrevented).toBe(true);
    expect(document.activeElement).toBe(textarea);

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

  it('returns focus to the message input after submitting with the send button', () => {
    const send = vi.spyOn(fixture.componentInstance.state, 'send').mockImplementation(() => undefined);
    const textarea = fixture.nativeElement.querySelector('textarea#message') as HTMLTextAreaElement;
    const button = fixture.nativeElement.querySelector(
      'button.send-button',
    ) as HTMLButtonElement;

    fixture.componentInstance.state.setDraft('Hola');
    fixture.detectChanges();
    button.click();

    expect(send).toHaveBeenCalledOnce();
    expect(document.activeElement).toBe(textarea);
  });

  it('restores focus after the assistant response enables the input again', async () => {
    const http = TestBed.inject(HttpTestingController);
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
    const textarea = fixture.nativeElement.querySelector('textarea#message') as HTMLTextAreaElement;
    const button = fixture.nativeElement.querySelector(
      'button.send-button',
    ) as HTMLButtonElement;

    fixture.componentInstance.state.setDraft('Hola');
    fixture.detectChanges();
    button.click();
    fixture.detectChanges();

    const request = http.expectOne('/api/v1/chat');
    request.flush({ answer: 'Respuesta', sources: [] });
    fixture.detectChanges();
    await fixture.whenStable();
    await new Promise((resolve) => setTimeout(resolve, 0));

    expect(document.activeElement).toBe(textarea);
    scrollTo.mockRestore();
    http.verify();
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

  it('shows one collapsed privacy notice for the conversation', async () => {
    const scrollTo = vi.spyOn(window, 'scrollTo').mockImplementation(() => undefined);
    const spanishNotice =
      'Conservamos el estado mínimo necesario durante 30 días desde tu última actividad.';
    const englishNotice =
      'We keep only the minimum state needed for 30 days after your last activity.';

    fixture.componentInstance.state.messages.set([
      {
        id: 'assistant-1',
        role: 'assistant',
        text: 'Primera respuesta',
        language: 'es',
        privacyNotice: {
          text: `${spanishNotice} ${englishNotice}`,
          version: 'v1',
          url: 'https://privacy.example.test',
        },
      },
      {
        id: 'assistant-2',
        role: 'assistant',
        text: 'Segunda respuesta',
        language: 'es',
        privacyNotice: {
          text: `${spanishNotice} ${englishNotice}`,
          version: 'v1',
          url: 'https://privacy.example.test',
        },
      },
    ]);
    fixture.detectChanges();
    await fixture.whenStable();

    const details = fixture.nativeElement.querySelectorAll('.privacy-summary');
    expect(details).toHaveLength(1);
    expect((details[0] as HTMLDetailsElement).open).toBe(false);
    expect(fixture.nativeElement.querySelectorAll('.message .privacy')).toHaveLength(0);
    expect(details[0].textContent).toContain(spanishNotice);
    expect(details[0].textContent).not.toContain(englishNotice);

    fixture.componentInstance.state.setLanguage('en');
    fixture.detectChanges();

    expect(details[0].textContent).toContain(englishNotice);
    expect(details[0].textContent).not.toContain(spanishNotice);

    scrollTo.mockRestore();
  });
});
