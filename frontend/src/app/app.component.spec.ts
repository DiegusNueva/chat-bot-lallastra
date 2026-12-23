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
});
