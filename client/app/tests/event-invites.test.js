import { describe, expect, it } from 'vitest';
import { invitationKey, isPendingInvitation, pendingInvitations, selfAttendeeOf } from '@/services/event-invites.js';

/** @param {any} extra @returns {any} raw 持ちのイベント形 */
const handyEvent = (extra = {}) => ({
  id: 'e1',
  calendarId: 'cal@example.com',
  summary: 'ランチ',
  raw: { organizer: { email: 'host@example.com' }, ...extra },
});

describe('selfAttendeeOf', () => {
  it('attendees の中から self=true のエントリを返す', () => {
    const evt = handyEvent({ attendees: [{ email: 'a@example.com' }, { email: 'me@example.com', self: true }] });
    expect(selfAttendeeOf(evt)).toEqual({ email: 'me@example.com', self: true });
  });

  it('attendees が無い・self が無い場合は null', () => {
    expect(selfAttendeeOf(handyEvent())).toBeNull();
    expect(selfAttendeeOf(handyEvent({ attendees: [{ email: 'a@example.com' }] }))).toBeNull();
  });
});

describe('isPendingInvitation', () => {
  it('自分の参加者エントリが needsAction なら招待中', () => {
    expect(isPendingInvitation(handyEvent({ attendees: [{ self: true, responseStatus: 'needsAction' }] }))).toBe(true);
  });

  it('responseStatus 未指定も needsAction 扱いで招待中', () => {
    expect(isPendingInvitation(handyEvent({ attendees: [{ self: true }] }))).toBe(true);
  });

  it('承諾済み・辞退済み・仮回答は招待中ではない', () => {
    for (const responseStatus of ['accepted', 'declined', 'tentative']) {
      expect(isPendingInvitation(handyEvent({ attendees: [{ self: true, responseStatus }] }))).toBe(false);
    }
  });

  it('他人の needsAction だけなら招待ではない', () => {
    expect(isPendingInvitation(handyEvent({ attendees: [{ email: 'a@example.com', responseStatus: 'needsAction' }] }))).toBe(false);
  });
});

describe('pendingInvitations', () => {
  it('未回答の招待だけを抽出する', () => {
    const events = [
      { ...handyEvent({ attendees: [{ self: true, responseStatus: 'needsAction' }] }), id: 'pending' },
      { ...handyEvent({ attendees: [{ self: true, responseStatus: 'accepted' }] }), id: 'accepted' },
      { ...handyEvent(), id: 'solo' },
    ];
    expect(pendingInvitations(events).map((evt) => evt.id)).toEqual(['pending']);
    expect(pendingInvitations(null)).toEqual([]);
  });
});

describe('invitationKey', () => {
  it('calendarId と eventId から安定したキーを返す', () => {
    expect(invitationKey(handyEvent())).toBe('cal@example.com|e1');
  });
});
