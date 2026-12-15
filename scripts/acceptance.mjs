import { execFileSync } from 'node:child_process';
import { lstatSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const read = file => readFileSync(resolve(root, file), 'utf8');
const required = ['目标与验收', '改动与风险', '验证证据', '审查与未验证项', '回退与复验'];

// PR text is untrusted. Parse it as data and never print or execute the author's input.
export function missingSections(body) {
  const found = new Set();
  let key;
  const text = (body ?? '').replace(/<!--[\s\S]*?(?:-->|$)/g, '');
  for (const line of text.split(/\r?\n/)) {
    const header = /^##\s+(.+)$/.exec(line.trim());
    if (header) { key = header[1].trim(); continue; }
    const value = line.trim().replace(/^[-*]\s*(?:\[[ xX]\])?\s*/, '');
    if (key && /[\p{L}\p{N}]/u.test(value) &&
        !/^(?:todo|tbd|n\/a|无|不适用|待补充|待填写)[。.!！]?$/i.test(value)) found.add(key);
  }
  return required.filter(name => !found.has(name));
}

export function privateFile(file) {
  return /(?:^|\/)(?:\.env(?:\.(?!example$)[^/]+)?|local\.properties|id_rsa|id_ed25519|credentials\.json|node_modules|DerivedData|\.gradle)(?:\/|$)/i.test(file)
    || /\.(?:apk|aab|ipa|porta|jks|keystore|p12|pfx|mobileprovision|sqlite(?:-wal|-shm)?|pem|key)$/i.test(file);
}

// Freeze existing exceptions at their measured size. Delete the exception when split.
const ceilings = new Map([
  ['android/src/main/java/com/hlhaya/porta/MainActivity.java',558],
  ['android/src/test/SmokeTest.java',568],
]);
const limit = path => ceilings.get(path) ?? 500;

const legacyViews = new Set(read('android/legacy-views.txt').trim().split(/\r?\n/).map(n => n+'.java'));
export function boundaries(file, source) {
  const errors = [];
  if (file.startsWith('android/src/main/') && /\b(?:SmokeTest|CoreChecks|ArchiveChecks|HistoryChecks|WorkspaceChecks|ProtocolChecks|PlazaChecks|FrameProbe|ReaderChecks|ScrollChecks|ThoughtChecks)\b|porta\.invalid/.test(source)) {
    errors.push('生产代码不得引用测试夹具');
  }
  const core = file.startsWith('android/src/main/java/') && file.endsWith('.java') &&
    !legacyViews.has(file.split('/').pop());
  if (core && /\bimport\s+(?:static\s+)?(?:android\.(?:view|widget|app)|androidx\.compose)\s*\./.test(source)) {
    errors.push('服务与存储层不能引用界面');
  }
  if (file.endsWith('.swift') && /\bNSAllowsArbitraryLoads\b/.test(source)) errors.push('禁止放宽传输限制');
  if (file.startsWith('android/src/main/') || file.startsWith('ios/Porta/')) {
    if (/setInstanceFollowRedirects\s*\(\s*true\s*\)/.test(source)) errors.push('禁止携带授权跟随跳转');
  }
  return errors;
}

function checkVersions(paths, readText, errors) {
  const manifest = readText('android/src/main/AndroidManifest.xml');
  const version = /android:versionName="([^"]+)"/.exec(manifest)?.[1];
  if (!version || !readText('android/README.md').startsWith('# Porta Android '+version+' ')) {
    errors.push('Android 说明与清单版本不一致');
  }
  for (const flag of ['allowBackup','usesCleartextTraffic']) {
    if (!manifest.includes('android:'+flag+'="false"')) errors.push('检查 Android '+flag);
  }
  if (/<key>\s*NSAllowsArbitraryLoads\s*<\/key>\s*<true\s*\/>/.test(readText('ios/Porta/Info.plist'))) {
    errors.push('禁止 iOS 任意明文请求');
  }
}

export function check(files, readText) {
  const errors = [];
  const warnings = [];
  const paths = new Set(files);
  for (const name of ['README.md','CONTRIBUTING.md','SECURITY.md','AGENTS.md','docs/standards.md',
    'docs/frontend-handoff.md','.github/PULL_REQUEST_TEMPLATE.md','.github/workflows/acceptance.yml',
    ...['bug','experience','feature'].map(n => '.github/ISSUE_TEMPLATE/' + n + '.yml')]) {
    if (!paths.has(name)) errors.push('缺少 ' + name);
  }
  for (const file of paths) {
    if (privateFile(file)) { errors.push('禁止提交敏感文件或构建产物 ' + file); continue; }
    if (file === '.github/PULL_REQUEST_TEMPLATE.md') {
      const headings = readText(file).split(/\r?\n/).filter(s => s.startsWith('## '));
      if (headings.join('|') !== required.map(s => '## ' + s).join('|')) errors.push('PR 模板标题不匹配');
    }
    if (!/\.(?:[mc]?js|tsx?|java|kt|swift)$/.test(file)) continue;
    const source = readText(file);
    const lines = source.trimEnd().split(/\r?\n/).length;
    if (lines > 500) warnings.push(file + ' (' + lines + ')');
    if (lines > limit(file)) errors.push('超过文件行数上限 ' + file);
    for (const issue of boundaries(file,source)) errors.push(file + ' · ' + issue);
  }
  checkVersions(paths, readText, errors);
  return { errors, warnings };
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const files = execFileSync('git',['ls-files','--cached','--others','--exclude-standard','-z'],
    { cwd:root, encoding:'utf8', maxBuffer:16*1024*1024 }).split('\0').filter(Boolean);
  const { errors, warnings } = check(files, file => {
    const target = resolve(root,file);
    if (!lstatSync(target).isFile()) throw Error('文件类型不支持 ' + file);
    return read(file);
  });
  if (process.env.GITHUB_EVENT_NAME === 'pull_request') {
    const pr = JSON.parse(readFileSync(process.env.GITHUB_EVENT_PATH, 'utf8')).pull_request;
    for (const section of missingSections(pr.body)) errors.push('PR 待填写 · ' + section);
  }
  if (warnings.length) console.warn('超过 500 行，改动时评估拆分',warnings.length,'个文件',warnings.slice(0,5));
  if (errors.length) { for (const error of errors) console.error(error); process.exitCode=1; }
  else console.log('PASS 贡献入口、源码边界、文件与版本检查');
}
