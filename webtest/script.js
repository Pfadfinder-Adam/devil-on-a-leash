// The page script as the app builds it (PageScript.java): three files, two placeholders. The report paths come from HostPolicy.java.
const fs = require('fs');
const main = __dirname + '/../app/src/main/';
const reports = JSON.parse('[' + /REPORTS = List\.of\(([^;]*)\);/.exec(fs.readFileSync(main + 'java/app/guard/web/HostPolicy.java', 'utf8'))[1] + ']');
module.exports = (words = [], block = reports) => ['locks.js', 'cookies.js', 'words.js'].map((f) => fs.readFileSync(main + 'assets/' + f, 'utf8')).join('\n')
  .replace('/*WORDS*/[]/*END*/', () => JSON.stringify(words)).replace('/*REPORTS*/[]/*END*/', () => JSON.stringify(block));
module.exports.reports = reports;
