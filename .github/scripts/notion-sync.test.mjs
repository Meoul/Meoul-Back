import assert from 'node:assert/strict';
import { test } from 'node:test';
import { issueNumberFromBranch, issueNumbersFromBody, startedIssues, statusOf } from './notion-sync.mjs';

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

test('브랜치와 열린 PR에서 작업 중인 이슈를 모은다', () => {
  const branches = [{ name: 'main' }, { name: 'feat/3-map' }];
  const pulls = [{ head: { ref: 'fix/5-crash' }, body: 'Closes #8' }];
  assert.deepEqual([...startedIssues(branches, pulls)].sort((a, b) => a - b), [3, 5, 8]);
});

test('지금 상태만으로 노션 상태를 정한다', () => {
  const started = new Set([3]);
  assert.equal(statusOf({ number: 1, state: 'open' }, started), '할 일');
  assert.equal(statusOf({ number: 3, state: 'open' }, started), '진행 중');
  assert.equal(statusOf({ number: 3, state: 'closed' }, started), '완료');
});
