import { Language } from '../chat/chat.models';

export const DEFAULT_LANGUAGE: Language = 'es';

export const UI_TEXT = {
  es: {
    title: 'Asistente de La Llastra',
    subtitle: 'Pregunta por tu estancia y te ayudaremos.',
    language: 'Idioma',
    spanish: 'Español',
    english: 'Inglés',
    accommodation: 'Alojamiento',
    unspecified: 'No especificado',
    hotel: 'Hotel Rural',
    apartments: 'Apartamentos',
    messageLabel: 'Tu mensaje',
    placeholder: 'Escribe tu pregunta...',
    send: 'Enviar',
    newConversation: 'Nueva conversación',
    loading: 'Consultando al asistente…',
    retry: 'Reintentar',
    blankMessage: 'Escribe un mensaje antes de enviarlo.',
    tooLong: 'El mensaje no puede superar los 4.000 caracteres.',
    genericError: 'No hemos podido procesar tu mensaje. Puedes reintentarlo.',
    networkError: 'No se ha podido conectar con el asistente. Puedes reintentarlo.',
    grounded: 'Respuesta basada en información verificada',
    fallback: 'Respuesta orientativa',
    confirmation: 'Requiere confirmación',
    sources: 'Fuentes consultadas',
    privacy: 'Aviso de privacidad',
    noMessages: 'Todavía no hay mensajes. ¿En qué podemos ayudarte?',
    guest: 'Tú',
    assistant: 'La Llastra',
    scrollToTop: 'Volver al comienzo',
  },
  en: {
    title: 'La Llastra assistant',
    subtitle: 'Ask about your stay and we will help you.',
    language: 'Language',
    spanish: 'Spanish',
    english: 'English',
    accommodation: 'Accommodation',
    unspecified: 'Not specified',
    hotel: 'Rural Hotel',
    apartments: 'Apartments',
    messageLabel: 'Your message',
    placeholder: 'Write your question…',
    send: 'Send',
    newConversation: 'New conversation',
    loading: 'Checking with the assistant…',
    retry: 'Retry',
    blankMessage: 'Write a message before sending it.',
    tooLong: 'The message cannot be longer than 4,000 characters.',
    genericError: 'We could not process your message. You can retry it.',
    networkError: 'We could not connect to the assistant. You can retry it.',
    grounded: 'Answer based on verified information',
    fallback: 'Guidance answer',
    confirmation: 'Confirmation required',
    sources: 'Consulted sources',
    privacy: 'Privacy notice',
    noMessages: 'No messages yet. How can we help?',
    guest: 'You',
    assistant: 'La Llastra',
    scrollToTop: 'Back to top',
  },
} as const;

export type UiText = (typeof UI_TEXT)[Language];

export function textFor(language: Language): UiText {
  return UI_TEXT[language];
}
