import assert from 'node:assert/strict';
import { test } from 'node:test';
import { jobLink } from '../js/links.js';

test('gespeicherte URL wird direkt verlinkt', () => {
  const job = { url: 'https://www.arbeitsagentur.de/jobsuche/jobdetail/1', title: 'Dev', companyName: 'A', channel: 'Arbeitsagentur' };
  assert.deepEqual(jobLink(job), { href: job.url, isSearch: false });
});

test('ohne URL: Websuche nach Titel, Firma und Kanal, sicher kodiert', () => {
  const link = jobLink({ url: null, title: 'Full Stack Developer', companyName: 'Müller & Söhne', channel: 'Stepstone' });
  assert.equal(link.isSearch, true);
  assert.equal(link.href, 'https://www.google.com/search?q=Full%20Stack%20Developer%20M%C3%BCller%20%26%20S%C3%B6hne%20Stepstone');
});

test('fehlender Kanal wird weggelassen', () => {
  const link = jobLink({ url: '', title: 'Dev', companyName: 'Firma', channel: null });
  assert.equal(link.href, 'https://www.google.com/search?q=Dev%20Firma');
});
