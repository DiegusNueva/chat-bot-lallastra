const storageValues = new WeakMap<TestStorage, Map<string, string>>();

class TestStorage implements Storage {
  constructor() {
    storageValues.set(this, new Map());
  }

  get length(): number {
    return this.values().size;
  }

  clear(): void {
    for (const key of this.values().keys()) {
      delete (this as unknown as Record<string, unknown>)[key];
    }
    this.values().clear();
  }

  getItem(key: string): string | null {
    return this.values().get(key) ?? null;
  }

  key(index: number): string | null {
    return Array.from(this.values().keys())[index] ?? null;
  }

  removeItem(key: string): void {
    this.values().delete(key);
    delete (this as unknown as Record<string, unknown>)[key];
  }

  setItem(key: string, value: string): void {
    const storedValue = String(value);
    this.values().set(key, storedValue);
    Object.defineProperty(this, key, {
      configurable: true,
      enumerable: true,
      value: storedValue,
    });
  }

  private values(): Map<string, string> {
    return storageValues.get(this)!;
  }
}

Object.defineProperty(globalThis, 'localStorage', {
  configurable: true,
  value: new TestStorage(),
});
