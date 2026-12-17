// GitHub 이슈를 노션 작업 DB에 맞춘다. 이슈 생성은 할 일, 브랜치 · PR은 진행 중, 이슈 닫힘은 완료.
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const NOTION = 'https://api.notion.com/v1';
const STATUS = { todo: '할 일', doing: '진행 중', done: '완료' };

export function issueNumberFromBranch(ref) {
  const m = /^[a-z]+\/(\d+)-/.exec(ref ?? '');
  return m ? Number(m[1]) : null;
}

export function issueNumbersFromBody(body) {
  const nums = [...(body ?? '').matchAll(/\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s+#(\d+)/gi)].map((m) => Number(m[1]));
  return [...new Set(nums)];
}

// 완료된 작업은 이슈가 다시 열려야만 할 일로 돌아간다.
export function nextStatus({ issueState, current, signal }) {
  if (issueState === 'closed') return STATUS.done;
  if (signal === 'reopened') return STATUS.todo;
  if (current === STATUS.done) return STATUS.done;
  if (signal === 'started') return STATUS.doing;
  if (current) return current;
  return STATUS.todo;
}

async function notion(path, method, body) {
  const res = await fetch(`${NOTION}${path}`, {
    method,
    headers: {
      Authorization: `Bearer ${process.env.NOTION_TOKEN}`,
      'Notion-Version': '2022-06-28',
      'Content-Type': 'application/json',
    },
    body: body && JSON.stringify(body),
  });
  if (!res.ok) throw new Error(`Notion ${method} ${path} ${res.status}: ${await res.text()}`);
  return res.json();
}

async function github(path) {
  const res = await fetch(`https://api.github.com${path}`, {
    headers: { Authorization: `Bearer ${process.env.GITHUB_TOKEN}`, Accept: 'application/vnd.github+json' },
  });
  if (!res.ok) throw new Error(`GitHub GET ${path} ${res.status}`);
  return res.json();
}

async function findOne(databaseId, filter) {
  const { results } = await notion(`/databases/${databaseId}/query`, 'POST', { filter, page_size: 1 });
  return results[0] ?? null;
}

async function upsert(issue, signal) {
  const env = process.env;
  const page = await findOne(env.NOTION_TASK_DB, { property: 'GitHub', url: { equals: issue.html_url } });
  const current = page?.properties?.['상태']?.status?.name;
  const milestone = issue.milestone
    ? await findOne(env.NOTION_MILESTONE_DB, { property: '이름', title: { equals: issue.milestone.title } })
    : null;
  const properties = {
    이름: { title: [{ text: { content: issue.title } }] },
    상태: { status: { name: nextStatus({ issueState: issue.state, current, signal }) } },
    GitHub: { url: issue.html_url },
    'GitHub 담당': { rich_text: [{ text: { content: issue.assignees.map((a) => a.login).join(', ') } }] },
    마일스톤: { relation: milestone ? [{ id: milestone.id }] : [] },
  };
  if (page) {
    await notion(`/pages/${page.id}`, 'PATCH', { properties });
  } else {
    properties['파트'] = { relation: [{ id: env.NOTION_PART_PAGE }] };
    await notion('/pages', 'POST', { parent: { database_id: env.NOTION_TASK_DB }, properties });
  }
  console.log(`#${issue.number} ${issue.title} -> ${properties['상태'].status.name}`);
}

async function main() {
  if (!process.env.NOTION_TOKEN) {
    console.log('NOTION_TOKEN이 없어 건너뛴다');
    return;
  }
  const event = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8'));
  const repo = process.env.GITHUB_REPOSITORY;
  const name = process.env.GITHUB_EVENT_NAME;

  if (name === 'issues') {
    if (event.issue.pull_request) return;
    // 이벤트 순서가 보장되지 않으므로 스냅샷 대신 지금 이슈를 읽는다.
    const issue = await github(`/repos/${repo}/issues/${event.issue.number}`);
    const signal = event.action === 'reopened' ? 'reopened' : null;
    await upsert(issue, signal);
  } else if (name === 'create') {
    const n = issueNumberFromBranch(event.ref);
    if (n) await upsert(await github(`/repos/${repo}/issues/${n}`), 'started');
  } else if (name === 'pull_request') {
    for (const n of issueNumbersFromBody(event.pull_request.body)) {
      await upsert(await github(`/repos/${repo}/issues/${n}`), 'started');
    }
  }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((e) => {
    console.error(e);
    process.exit(1);
  });
}
