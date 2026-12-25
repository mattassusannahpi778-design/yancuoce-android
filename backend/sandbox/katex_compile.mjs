#!/usr/bin/env node
/**
 * Server-side KaTeX HTML compiler executed inside the Linux Sandbox container.
 * Reads raw HTML from stdin, walks text segments outside <style>/<script>/<code>/<pre>,
 * compiles $$...$$, \[...\], $...$, \(...\) using KaTeX with `output: 'html'` (ZERO doubled MathML!),
 * and injects bundled katex.min.css inline so the output HTML is 100% self-contained & offline-ready.
 */
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const require = createRequire(import.meta.url);
let katex;
let katexCss = '';
try {
  katex = require('/usr/local/lib/node_modules/katex');
  const cssPath = '/usr/local/lib/node_modules/katex/dist/katex.min.css';
  if (fs.existsSync(cssPath)) {
    katexCss = fs.readFileSync(cssPath, 'utf8');
  }
} catch {
  try {
    katex = require('katex');
  } catch {
    katex = null;
  }
}

function unescapeHtmlEntities(str) {
  return str
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&amp;/g, '&')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'");
}

function renderTextSegment(text) {
  if (!katex || !text || (!text.includes('$') && !text.includes('\\(') && !text.includes('\\['))) {
    return text;
  }
  const renderOne = (rawTex, displayMode) => {
    try {
      const decoded = unescapeHtmlEntities(rawTex).trim();
      if (!decoded) return rawTex;
      return katex.renderToString(decoded, {
        displayMode,
        output: 'html',
        throwOnError: false,
        strict: false,
      });
    } catch {
      return rawTex;
    }
  };

  let out = text.replace(/\$\$([\s\S]+?)\$\$/g, (_, tex) => renderOne(tex, true));
  out = out.replace(/\\\[([\s\S]+?)\\\]/g, (_, tex) => renderOne(tex, true));
  out = out.replace(/\\\(([\s\S]+?)\\\)/g, (_, tex) => renderOne(tex, false));
  // Note: because we operate strictly on text segments between HTML tags, '<' and '>' inside $...$ (e.g. $t-1 < [t] \le t$) are 100% safe!
  out = out.replace(/(?<!\\)\$([^$\n]+?)\$/g, (_, tex) => renderOne(tex, false));
  return out;
}

function compileHtml(rawHtml) {
  if (!rawHtml) return '';
  // Split preserving raw blocks (<style>, <script>, <code>, <pre>, <svg>) and HTML tags
  const tokenRegex = /(<(?:style|script|code|pre|svg)\b[^>]*>[\s\S]*?<\/(?:style|script|code|pre|svg)>|<[^>]+>)/gi;
  const parts = rawHtml.split(tokenRegex);
  let compiled = parts
    .map((part, idx) => (idx % 2 === 1 ? part : renderTextSegment(part)))
    .join('');

  if (katexCss && !compiled.includes('/* ycc-katex-inline */')) {
    const styleTag = `<style>/* ycc-katex-inline */\n${katexCss}\n.katex-mathml{display:none!important;}\nsvg{max-width:100%;height:auto;}\nimg{max-width:100%;height:auto;}\n</style>`;
    if (/<\/head>/i.test(compiled)) {
      compiled = compiled.replace(/<\/head>/i, `${styleTag}</head>`);
    } else if (/<head[^>]*>/i.test(compiled)) {
      compiled = compiled.replace(/<head([^>]*)>/i, `<head$1>${styleTag}`);
    } else {
      compiled = `${styleTag}${compiled}`;
    }
  }
  return compiled;
}

const chunks = [];
process.stdin.on('data', (c) => chunks.push(c));
process.stdin.on('end', () => {
  const input = Buffer.concat(chunks).toString('utf8');
  process.stdout.write(compileHtml(input));
});
