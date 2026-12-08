import { tokenStore } from './tokenStore';

const API_BASE_URL = import.meta.env.VITE_API_URL || '/api/v1';
const MIN_RETRY_MS = 2_000;
const MAX_RETRY_MS = 60_000;

/** Event names in one chunk of a text/event-stream ("event:notification\ndata:new\n\n" blocks). */
export function parseEvents(chunk: string): { events: string[]; rest: string } {
  const events: string[] = [];
  const blocks = chunk.split('\n\n');
  const rest = blocks.pop() ?? '';
  for (const block of blocks) {
    const name = block.split('\n').find(l => l.startsWith('event:'))?.slice(6).trim();
    if (name) events.push(name);
  }
  return { events, rest };
}

/**
 * Live push for the bell. Uses fetch rather than EventSource because EventSource can't send the
 * Authorization header. Reconnects with backoff; after a reconnect it calls onChange once so anything
 * missed while offline is picked up. Returns a function that stops it.
 */
export function subscribeToNotifications(onChange: () => void): () => void {
  let stopped = false;
  let controller: AbortController | null = null;
  let timer: ReturnType<typeof setTimeout> | undefined;
  let retry = MIN_RETRY_MS;
  let connectedBefore = false;

  const schedule = () => {
    if (stopped) return;
    timer = setTimeout(connect, retry);
    retry = Math.min(retry * 2, MAX_RETRY_MS);
  };

  async function connect() {
    const token = tokenStore.getToken();
    if (!token) return schedule();
    controller = new AbortController();
    try {
      const res = await fetch(`${API_BASE_URL}/students/me/notifications/stream`, {
        headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
        signal: controller.signal,
      });
      if (!res.ok || !res.body) throw new Error(`stream ${res.status}`);
      retry = MIN_RETRY_MS;
      const reader = res.body.pipeThrough(new TextDecoderStream()).getReader();
      let buffer = '';
      for (;;) {
        const { value, done } = await reader.read();
        if (done) break;
        const { events, rest } = parseEvents(buffer + value);
        buffer = rest;
        for (const e of events) {
          if (e === 'notification' || (e === 'ready' && connectedBefore)) onChange();
          if (e === 'ready') connectedBefore = true;
        }
      }
    } catch {
      if (stopped) return;
    }
    schedule();
  }

  connect();
  return () => {
    stopped = true;
    controller?.abort();
    clearTimeout(timer);
  };
}
