/* eslint-disable @typescript-eslint/no-explicit-any */
declare module "epubjs" {
  export interface NavItem {
    id: string;
    href: string;
    label: string;
    subitems?: NavItem[];
    parent?: string;
  }

  export interface Contents {
    document: Document;
    content?: HTMLElement;
    window?: Window;
    [key: string]: any;
  }

  export interface Navigation {
    toc: NavItem[];
    landmarks: any[];
  }

  export interface RenditionOptions {
    width?: string | number;
    height?: string | number;
    ignoreClass?: string;
    manager?: string;
    view?: string;
    flow?: "paginated" | "scrolled" | "scrolled-doc" | "auto";
    layout?: string;
    spread?: "auto" | "none" | "always";
    minSpreadWidth?: number;
    stylesheet?: string;
    resizeOnOrientationChange?: boolean;
    script?: string;
    snap?: boolean;
    defaultDirection?: string;
    allowScriptedContent?: boolean;
  }

  export interface Location {
    start: {
      cfi: string;
      displayed: { page: number; total: number };
      href: string;
      index: number;
      location: number;
      percentage: number;
    };
    end: {
      cfi: string;
      displayed: { page: number; total: number };
      href: string;
      index: number;
      location: number;
      percentage: number;
    };
    atStart?: boolean;
    atEnd?: boolean;
  }

  export class Themes {
    register(name: string, styles: any): void;
    select(name: string): void;
    fontSize(size: string): void;
    font(family: string): void;
  }

  export interface Hook {
    register(callback: (...args: any[]) => void): void;
    trigger(...args: any[]): Promise<any>;
  }

  export class Rendition {
    themes: Themes;
    hooks: {
      content: Hook;
      render: Hook;
      display: Hook;
      layout: Hook;
      [key: string]: any;
    };
    getContents(): Contents[];
    display(target?: string): Promise<void>;
    prev(): Promise<void>;
    next(): Promise<void>;
    destroy(): void;
    on(event: "relocated", listener: (location: Location) => void): void;
    on(event: "keyup", listener: (event: KeyboardEvent) => void): void;
    on(event: string, listener: (...args: any[]) => void): void;
    off(event: string, listener: (...args: any[]) => void): void;
    currentLocation(): Location;
  }

  export class Book {
    ready: Promise<any>;
    loaded: {
      navigation: Promise<Navigation>;
      metadata: Promise<any>;
      spine: Promise<any>;
      cover: Promise<string>;
    };
    locations: {
      generate(chars?: number): Promise<string[]>;
      length(): number;
      percentageFromCfi(cfi: string): number;
      cfiFromPercentage(percentage: number): string;
    };
    renderTo(
      element: HTMLElement | string,
      options?: RenditionOptions,
    ): Rendition;
    destroy(): void;
  }

  export default function ePub(
    urlOrData: string | ArrayBuffer,
    options?: any,
  ): Book;
}
