// Must be the FIRST import of the test entry: axios decides which adapter to use (XHR vs
// Node http) the moment it is evaluated, so the browser globals have to exist before it loads.
import { JSDOM } from "jsdom";

const dom = new JSDOM("<!doctype html><html><body><div id='root'></div></body></html>", {
  url: "https://localhost:3000/",
  pretendToBeVisual: true,
});
const w = dom.window;

globalThis.__dom = dom;
globalThis.window = w;
globalThis.document = w.document;
globalThis.XMLHttpRequest = w.XMLHttpRequest;
globalThis.HTMLElement = w.HTMLElement;
globalThis.Node = w.Node;
globalThis.Event = w.Event;
globalThis.MutationObserver = w.MutationObserver;
globalThis.getComputedStyle = w.getComputedStyle.bind(w);
globalThis.requestAnimationFrame = w.requestAnimationFrame.bind(w);
globalThis.cancelAnimationFrame = w.cancelAnimationFrame.bind(w);
Object.defineProperty(globalThis, "navigator", { value: w.navigator, configurable: true });
globalThis.IS_REACT_ACT_ENVIRONMENT = true;
