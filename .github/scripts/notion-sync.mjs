// GitHub 이슈를 노션 작업 DB에 맞춘다. 열린 이슈는 할 일, 이슈 번호로 판 브랜치나 닫는 PR이 있으면 진행 중, 닫히면 완료.
// 이벤트 순서나 누락에 흔들리지 않도록 실행할 때마다 GitHub의 지금 상태로 전체를 다시 맞춘다.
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

export function statusOf(issue, started) {
  if (issue.state === 'closed') return STATUS.done;
  return started.has(issue.number) ? STATUS.doing : STATUS.todo;
}

// 열린 PR의 브랜치 이름과 본문, 남아 있는 브랜치에서 작업 중인 이슈 번호를 모은다.
export function startedIssues(branches, pulls) {
  const nums = branches.map((b) => issueNumberFromBranch(b.name));
  for (const pr of pulls) nums.push(issueNumberFromBranch(pr.head.ref), ...issueNumbersFromBody(pr.body));
  return new Set(nums.filter(Boolean));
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

async function notionAll(databaseId, filter) {
  const pages = [];
  let cursor;
  do {
    const r = await notion(`/databases/${databaseId}/query`, 'POST', { filter, start_cursor: cursor, page_size: 100 });
    pages.push(...r.results);
    cursor = r.has_more ? r.next_cursor : undefined;
  } while (cursor);
  return pages;
}

async function githubAll(path) {
  const items = [];
  for (let page = 1; ; page++) {
    const sep = path.includes('?') ? '&' : '?';
    const res = await fetch(`https://api.github.com${path}${sep}per_page=100&page=${page}`, {
      headers: { Authorization: `Bearer ${process.env.GITHUB_TOKEN}`, Accept: 'application/vnd.github+json' },
    });
    if (!res.ok) throw new Error(`GitHub GET ${path} ${res.status}`);
    const batch = await res.json();
    items.push(...batch);
    if (batch.length < 100) return items;
  }
}

const text = (rich) => (rich ?? []).map((t) => t.plain_text).join('');

async function main() {
  if (!process.env.NOTION_TOKEN) {
    console.log('NOTION_TOKEN이 없어 건너뛴다');
    return;
  }
  const { NOTION_TASK_DB, NOTION_MILESTONE_DB, NOTION_PART_PAGE, GITHUB_REPOSITORY: repo } = process.env;

  const [issues, branches, pulls, tasks, milestones] = await Promise.all([
    githubAll(`/repos/${repo}/issues?state=all`),
    githubAll(`/repos/${repo}/branches`),
    githubAll(`/repos/${repo}/pulls?state=open`),
    notionAll(NOTION_TASK_DB, { property: 'GitHub', url: { contains: `github.com/${repo}/issues/` } }),
    notionAll(NOTION_MILESTONE_DB),
  ]);
  const started = startedIssues(branches, pulls);
  const taskByUrl = new Map(tasks.map((t) => [t.properties.GitHub.url, t]));
  const milestoneId = new Map(milestones.map((m) => [text(m.properties['이름'].title), m.id]));

  for (const issue of issues.filter((i) => !i.pull_request)) {
    const page = taskByUrl.get(issue.html_url);
    const status = statusOf(issue, started);
    const assignees = issue.assignees.map((a) => a.login).join(', ');
    const properties = {
      이름: { title: [{ text: { content: issue.title } }] },
      상태: { status: { name: status } },
      GitHub: { url: issue.html_url },
      'GitHub 담당': { rich_text: [{ text: { content: assignees } }] },
    };
    // 노션에 같은 이름의 마일스톤이 없으면 이미 걸린 연결을 지우지 않는다.
    const msId = issue.milestone ? milestoneId.get(issue.milestone.title) : null;
    if (!issue.milestone) properties['마일스톤'] = { relation: [] };
    else if (msId) properties['마일스톤'] = { relation: [{ id: msId }] };
    else console.log(`#${issue.number} 마일스톤 '${issue.milestone.title}'이 노션에 없다`);

    if (!page) {
      properties['파트'] = { relation: [{ id: NOTION_PART_PAGE }] };
      await notion('/pages', 'POST', { parent: { database_id: NOTION_TASK_DB }, properties });
      console.log(`#${issue.number} 추가 -> ${status}`);
      continue;
    }
    const p = page.properties;
    const currentMs = (p['마일스톤']?.relation ?? []).map((r) => r.id).join();
    const same =
      text(p['이름'].title) === issue.title &&
      p['상태']?.status?.name === status &&
      text(p['GitHub 담당']?.rich_text) === assignees &&
      (!properties['마일스톤'] || currentMs === properties['마일스톤'].relation.map((r) => r.id).join());
    if (same) continue;
    await notion(`/pages/${page.id}`, 'PATCH', { properties });
    console.log(`#${issue.number} 갱신 -> ${status}`);
  }
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((e) => {
    console.error(e);
    process.exit(1);
  });
}
