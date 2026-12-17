import assert from 'node:assert/strict';
import { test } from 'node:test';
import { issueNumberFromBranch, issueNumbersFromBody, nextStatus } from './notion-sync.mjs';

test('브랜치 이름에서 이슈 번호를 읽는다', () => {
  assert.equal(issueNumberFromBranch('feat/12-onboarding'), 12);
  assert.equal(issueNumberFromBranch('dev'), null);
  assert.equal(issueNumberFromBranch('feat/onboarding'), null);
});

test('PR 본문에서 닫는 이슈 번호를 읽는다', () => {
  assert.deepEqual(issueNumbersFromBody('- Closes #3\nfixes #7, Resolves #3'), [3, 7]);
  assert.deepEqual(issueNumbersFromBody('- Closes #'), []);
  assert.deepEqual(issueNumbersFromBody(null), []);
});

test('상태를 정한다', () => {
  assert.equal(nextStatus({ issueState: 'open' }), '할 일');
  assert.equal(nextStatus({ issueState: 'open', signal: 'started' }), '진행 중');
  assert.equal(nextStatus({ issueState: 'open', current: '진행 중' }), '진행 중');
  assert.equal(nextStatus({ issueState: 'closed', current: '진행 중' }), '완료');
  assert.equal(nextStatus({ issueState: 'open', current: '완료', signal: 'reopened' }), '할 일');
  assert.equal(nextStatus({ issueState: 'open', current: '완료' }), '완료');
  assert.equal(nextStatus({ issueState: 'open', current: '완료', signal: 'started' }), '완료');
});
