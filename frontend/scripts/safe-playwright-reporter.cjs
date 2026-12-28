const path = require('node:path');

// Emit only repository-relative locations. Browser error messages can contain tokens.
module.exports = class SafePlaywrightReporter {
  onTestEnd(test, result) {
    if (result.status === 'passed' || result.status === 'skipped') return;
    const file = path.relative(process.cwd(), test.location.file).split(path.sep).join('/');
    if (/^tests\/[a-z0-9.-]+\.ts$/.test(file)) {
      console.log(`1) [chromium] › ${file}:${test.location.line}:${test.location.column}`);
    }
  }
};
