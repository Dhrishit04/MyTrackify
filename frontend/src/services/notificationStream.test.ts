import { expect, it } from 'vitest';
import { parseEvents } from './notificationStream';

it('splits complete SSE blocks and keeps the partial tail for the next chunk', () => {
  const first = parseEvents('event:ready\ndata:ok\n\n:ping\n\nevent:notif');
  expect(first.events).toEqual(['ready']);
  expect(first.rest).toBe('event:notif');

  const second = parseEvents(first.rest + 'ication\ndata:new\n\n');
  expect(second.events).toEqual(['notification']);
  expect(second.rest).toBe('');
});
