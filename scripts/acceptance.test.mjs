import test from 'node:test';
import assert from 'node:assert/strict';
import { boundaries, missingSections, privateFile } from './acceptance.mjs';

test('empty, placeholder and comment-only sections do not satisfy review', () => {
  const titles = ['目标与验收','改动与风险','验证证据','审查与未验证项','回退与复验'];
  const valid = titles.map(s => '## '+s+'\n已记录实际操作').join('\n');
  assert.deepEqual(missingSections(valid),[]);
  for (const value of ['','<!-- example -->','- [ ]','TODO','不适用']) {
    assert.deepEqual(missingSections(valid.replace('已记录实际操作',value)),[titles[0]]);
  }
  assert.equal(missingSections(null).length,5);
});

test('private material stays out of Git, samples and source names are allowed',()=>{
  for (const p of ['.env','a/.env.local','k/debug.jks','test.ipa','private/backup.PORTA','profile.sqlite-wal','id_ed25519','x.P12']) {
    assert.equal(privateFile(p),true,p);
  }
  for (const p of ['.env.example','docs/keys.md','src/Key.java']) assert.equal(privateFile(p),false,p);
});

test('keep fixtures out of production and UI out of services',()=>{
  const base = 'android/src/main/java/com/hlhaya/porta/';
  const service = base+'Relay.java';
  for(const name of ['AnswerActions','AnswerVersions','DraftMaterial','ChatArchive']) {
    assert.equal(boundaries(base+name+'.java','import android.view.View;').length,1);
    assert.equal(boundaries(base+name+'.java','CoreChecks.run();').length,1);
  }
  for (const code of ['import android.widget.TextView;', 'new SmokeTest();','c.setInstanceFollowRedirects(true)']) {
    assert.equal(boundaries(service,code).length,1);
  }
  assert.deepEqual(boundaries(service,'c.setInstanceFollowRedirects(false);'),[]);
  assert.deepEqual(boundaries('android/src/test/SmokeTest.java','new SmokeTest();'),[]);
});
