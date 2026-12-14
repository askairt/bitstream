#!/usr/bin/env python3
"""i18n workbench for Bitstream.

The app keeps its strings in three typed Kotlin buckets because one class would
hit the dex 255-argument limit:

  base    BitStrings        English + one file per language
  extra   BitStringsExtra    optional strings, all languages in ExtraTranslations.kt
  extra2  BitStringsExtra2   newest strings, currently only Indonesian

Missing fields fall back to the English default, which is why the UI can show
English in a translated language. This tool makes that visible and fixable:

  audit                     coverage per language and bucket
  export --lang es          write a translation job for one language
  apply i18n/id.json        merge a finished job into the Kotlin sources
  translate --lang es       machine-translate the gaps, then apply
  check --min 95            exit 1 when a language is below the threshold

Placeholders in lambdas are exposed as printf tokens (%1$s, %2$s) so a
translator or a machine can move them around safely. `apply` turns them back
into Kotlin interpolation, and refuses a translation that dropped a token.

Machine translation uses MyMemory (no key). Results are cached under build/, so
re-running only translates what is still missing.
"""

from __future__ import annotations

import argparse
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from urllib.error import HTTPError
from dataclasses import dataclass, replace
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
I18N = ROOT / "app/src/main/java/com/bitstream/app/ui/i18n"
STRINGS = I18N / "Strings.kt"
EXTRA = I18N / "ExtraTranslations.kt"
CACHE = ROOT / "build" / "i18n-cache.json"
BUCKETS = ("base", "extra", "extra2")


@dataclass(frozen=True)
class Lang:
    code: str
    name: str
    base_file: str
    base_marker: str
    extra: str | None
    extra2: str | None
    pair: str


def _lang(code, name, base_file, extra, extra2=None, pair=None):
    return Lang(
        code=code,
        name=name,
        base_file=base_file,
        base_marker=f"val {name}Strings = BitStrings(",
        extra=extra,
        extra2=extra2,
        pair=pair or f"en|{code}",
    )


LANGS = {item.code: item for item in [
    _lang("id", "Indonesian", "Strings.kt", "EXTRA_ID", "EXTRA2_ID"),
    _lang("es", "Spanish", "SpanishStrings.kt", "EXTRA_ES"),
    _lang("pt", "Portuguese", "PortugueseStrings.kt", "EXTRA_PT"),
    _lang("fr", "French", "FrenchStrings.kt", "EXTRA_FR"),
    _lang("de", "German", "GermanStrings.kt", "EXTRA_DE"),
    _lang("ru", "Russian", "RussianStrings.kt", "EXTRA_RU"),
    _lang("it", "Italian", "ItalianStrings.kt", "EXTRA_IT"),
    _lang("nl", "Dutch", "DutchStrings.kt", "EXTRA_NL"),
    _lang("pl", "Polish", "PolishStrings.kt", "EXTRA_PL"),
    _lang("tr", "Turkish", "TurkishStrings.kt", "EXTRA_TR"),
    _lang("ar", "Arabic", "ArabicStrings.kt", "EXTRA_AR"),
    _lang("fa", "Persian", "PersianStrings.kt", "EXTRA_FA"),
    _lang("hi", "Hindi", "HindiStrings.kt", "EXTRA_HI"),
    _lang("zh", "Chinese", "ChineseStrings.kt", "EXTRA_ZH", pair="en|zh-CN"),
    _lang("ja", "Japanese", "JapaneseStrings.kt", "EXTRA_JA"),
    _lang("ko", "Korean", "KoreanStrings.kt", "EXTRA_KO"),
    _lang("vi", "Vietnamese", "VietnameseStrings.kt", "EXTRA_VI"),
    _lang("th", "Thai", "ThaiStrings.kt", "EXTRA_TH"),
    _lang("ms", "Malay", "MalayStrings.kt", "EXTRA_MS"),
    _lang("ro", "Romanian", "RomanianStrings.kt", "EXTRA_RO"),
    _lang("hu", "Hungarian", "HungarianStrings.kt", "EXTRA_HU"),
    _lang("cs", "Czech", "CzechStrings.kt", "EXTRA_CS"),
    _lang("sk", "Slovak", "SlovakStrings.kt", "EXTRA_SK"),
    _lang("hr", "Croatian", "CroatianStrings.kt", "EXTRA_HR"),
    _lang("sr", "Serbian", "SerbianStrings.kt", "EXTRA_SR"),
    _lang("el", "Greek", "GreekStrings.kt", "EXTRA_EL"),
    _lang("he", "Hebrew", "HebrewStrings.kt", "EXTRA_HE"),
    _lang("sv", "Swedish", "SwedishStrings.kt", "EXTRA_SV"),
    _lang("da", "Danish", "DanishStrings.kt", "EXTRA_DA"),
    _lang("fi", "Finnish", "FinnishStrings.kt", "EXTRA_FI"),
    _lang("no", "Norwegian", "NorwegianStrings.kt", "EXTRA_NO"),
    _lang("uk", "Ukrainian", "UkrainianStrings.kt", "EXTRA_UK"),
    _lang("bn", "Bengali", "BengaliStrings.kt", "EXTRA_BN"),
]}


@dataclass(frozen=True)
class Field:
    name: str
    type: str
    expr: str

    @property
    def is_lambda(self) -> bool:
        return "->" in self.type


FIELDS: dict[str, dict[str, Field]] = {}

# Fields that hold branching logic or already translated labels, not text. They
# dispatch to properties on the instance, so the English default is correct for
# every language and there is nothing to translate.
NEUTRAL = {
    "base": set(),
    "extra": {"setupCategoryName", "setupContentName"},
    "extra2": set(),
}


def class_body(text: str, start: str, end: str) -> str:
    i = text.index(start)
    j = text.index(end, i)
    return text[i:j]


def parse_decls(body: str) -> dict[str, Field]:
    """Parse `val name: Type` lines, with or without a default expression."""
    starts = [m.start() for m in re.finditer(r'^    val ([A-Za-z0-9_]+):', body, re.M)]
    out: dict[str, Field] = {}
    for index, start in enumerate(starts):
        end = starts[index + 1] if index + 1 < len(starts) else len(body)
        chunk = body[start:end].split("\n)")[0]
        match = re.match(r'    val ([A-Za-z0-9_]+):\s*(.*)', chunk, re.S)
        if not match:
            continue
        name, rest = match.groups()
        rest = rest.strip().rstrip(",").strip()
        if "=" in rest:
            type_text, expr = rest.split("=", 1)
            out[name] = Field(name, type_text.strip(), expr.strip().rstrip(",").strip())
        else:
            out[name] = Field(name, rest.strip(), "")
    return out


def parse_assignments(text: str, marker: str) -> dict[str, str]:
    """Parse `    key = value,` lines inside one named-argument block."""
    i = text.index(marker)
    j = text.index("\n)", i)
    body = text[i:j]
    starts = [
        (m.start(), m.group(1))
        for m in re.finditer(r'^    ([A-Za-z0-9_]+)\s*=', body, re.M)
    ]
    out: dict[str, str] = {}
    for index, (start, _) in enumerate(starts):
        end = starts[index + 1][0] if index + 1 < len(starts) else len(body)
        match = re.match(r'    ([A-Za-z0-9_]+)\s*=\s*(.*)', body[start:end], re.S)
        if match:
            out[match.group(1)] = match.group(2).strip().rstrip(",").strip()
    return out


def load_fields() -> dict[str, dict[str, Field]]:
    text = STRINGS.read_text()
    base = parse_decls(class_body(text, "data class BitStrings(", "data class BitStringsExtra"))
    base.pop("extra", None)
    base.pop("extra2", None)
    # BitStrings has required fields, so the English text lives in EnglishStrings.
    english = parse_assignments(text, "val EnglishStrings = BitStrings(")
    for name, field in list(base.items()):
        if not field.expr and name in english:
            base[name] = Field(name, field.type, english[name])
    extra = parse_decls(class_body(text, "data class BitStringsExtra(", "data class BitStringsExtra2"))
    extra2 = parse_decls(class_body(text, "data class BitStringsExtra2(", "val EnglishStrings"))
    return {"base": base, "extra": extra, "extra2": extra2}


def block_for(lang: Lang, bucket: str) -> tuple[Path, str] | None:
    if bucket == "base":
        return I18N / lang.base_file, lang.base_marker
    if bucket == "extra":
        if not lang.extra:
            return None
        return EXTRA, f"private val {lang.extra} = BitStringsExtra("
    if bucket == "extra2":
        marker = lang.extra2 or f"EXTRA2_{lang.code.upper()}"
        if f"private val {marker} = BitStringsExtra2(" not in EXTRA.read_text():
            return None
        return EXTRA, f"private val {marker} = BitStringsExtra2("
    raise ValueError(bucket)


EXTRA2_MAP_MARKER = "private val EXTRA2_BY_LANG: Map<String, BitStringsExtra2> = mapOf("


def add_extra2_mapping(code: str, marker: str) -> None:
    text = EXTRA.read_text()
    i = text.index(EXTRA2_MAP_MARKER)
    j = text.index("\n)", i)
    body = text[i:j]
    if re.search(r'"' + re.escape(code) + r'"\s+to\s+' + re.escape(marker), body):
        return
    prefix = text[:j]
    split = prefix.split("\n")
    for index in range(len(split) - 1, -1, -1):
        if split[index].strip():
            if not split[index].rstrip().endswith(","):
                split[index] = split[index].rstrip() + ","
            break
    prefix = "\n".join(split)
    EXTRA.write_text(prefix + f'\n    "{code}" to {marker},' + text[j:])


def ensure_extra2(lang: Lang) -> Lang:
    """Create an empty extra2 block and map entry for a language on demand."""
    if lang.extra2:
        return lang
    marker = f"EXTRA2_{lang.code.upper()}"
    text = EXTRA.read_text()
    block = f"private val {marker} = BitStringsExtra2("
    if block not in text:
        map_position = text.index(EXTRA2_MAP_MARKER)
        text = (
            text[:map_position]
            + f"private val {marker} = BitStringsExtra2(\n)\n\n"
            + text[map_position:]
        )
        EXTRA.write_text(text)
    add_extra2_mapping(lang.code, marker)
    updated = replace(lang, extra2=marker)
    LANGS[lang.code] = updated
    return updated


def assigned_keys(path: Path, marker: str) -> set[str]:
    text = path.read_text()
    i = text.index(marker)
    j = text.index("\n)", i)
    return set(re.findall(r'^\s{4}([A-Za-z0-9_]+)\s*=', text[i:j], re.M))


def unescape(value: str) -> str:
    out: list[str] = []
    i = 0
    simple = {
        "n": "\n", "t": "\t", "r": "\r", "b": "\b", "f": "\f",
        '"': '"', "\\": "\\", "$": "$", "'": "'",
    }
    while i < len(value):
        char = value[i]
        if char == "\\" and i + 1 < len(value):
            nxt = value[i + 1]
            if nxt in simple:
                out.append(simple[nxt])
                i += 2
                continue
            if nxt == "u" and i + 5 < len(value):
                out.append(chr(int(value[i + 2:i + 6], 16)))
                i += 6
                continue
            out.append(nxt)
            i += 2
            continue
        out.append(char)
        i += 1
    return "".join(out)


def escape(value: str) -> str:
    out: list[str] = []
    for char in value:
        if char == "\\":
            out.append("\\\\")
        elif char == '"':
            out.append('\\"')
        elif char == "\n":
            out.append("\\n")
        elif char == "\t":
            out.append("\\t")
        elif char == "\r":
            out.append("\\r")
        elif char == "$":
            out.append("\\$")
        else:
            out.append(char)
    return "".join(out)


def lambda_params(field: Field) -> list[str]:
    match = re.match(r"^\{(.*?)->", field.expr, re.S)
    if not match:
        return []
    raw = match.group(1)
    return [part.strip().split(":")[0].strip() for part in raw.split(",") if part.strip()]


def extract_template(field: Field) -> tuple[str, list[str], str | None]:
    """Return (kind, params, template). kind is plain, lambda or manual."""
    expr = field.expr.strip()
    if not field.is_lambda:
        if expr.startswith('"') and expr.endswith('"'):
            return "plain", [], unescape(expr[1:-1])
        return "manual", [], None
    match = re.match(r"^\{(.*?)->(.*)\}$", expr, re.S)
    if not match:
        return "manual", [], None
    params = lambda_params(field)
    body = match.group(2).strip()
    if not (body.startswith('"') and body.endswith('"')):
        return "manual", params, None
    template = unescape(body[1:-1])
    ordered = sorted(enumerate(params, 1), key=lambda item: len(item[1]), reverse=True)
    for index, name in ordered:
        template = re.sub(r"\$\{" + re.escape(name) + r"\}", f"%{index}$s", template)
        template = re.sub(r"\$" + re.escape(name) + r"(?![A-Za-z0-9_])", f"%{index}$s", template)
    return "lambda", params, template


def render_entry(field: Field, value: str) -> str:
    value = value.strip()
    if field.is_lambda:
        if value.startswith("{"):
            return f"    {field.name} = {value},"
        kind, params, _ = extract_template(field)
        if kind != "lambda":
            raise ValueError("needs a raw Kotlin lambda")
        if not params:
            return f'    {field.name} = {{ "{escape(value)}" }},'
        for index in range(1, len(params) + 1):
            if f"%{index}$s" not in value:
                raise ValueError(f"missing %{index}$s")
        parts = re.split(r"(%\d+\$s)", value)
        rendered: list[str] = []
        for part in parts:
            match = re.fullmatch(r"%(\d+)\$s", part)
            if match:
                rendered.append("${" + params[int(match.group(1)) - 1] + "}")
            else:
                rendered.append(escape(part))
        joined = "".join(rendered)
        return f'    {field.name} = {{ {", ".join(params)} -> "{joined}" }},'
    return f'    {field.name} = "{escape(value)}",'


def insert_assignments(path: Path, marker: str, lines: list[str]) -> None:
    text = path.read_text()
    i = text.index(marker)
    j = text.index("\n)", i)
    prefix = text[:j]
    split = prefix.split("\n")
    for index in range(len(split) - 1, -1, -1):
        if split[index].strip():
            if (
                split[index].startswith("    ")
                and "=" in split[index]
                and not split[index].rstrip().endswith(",")
            ):
                split[index] = split[index].rstrip() + ","
            break
    prefix = "\n".join(split)
    path.write_text(prefix + "\n" + "\n".join(lines) + text[j:])


def remove_assignment(path: Path, marker: str, name: str) -> bool:
    text = path.read_text()
    i = text.index(marker)
    j = text.index("\n)", i)
    body = text[i:j]
    new_body, count = re.subn(
        r'^\s{4}' + re.escape(name) + r'\s*=.*\n', "", body, count=1, flags=re.M
    )
    if not count:
        return False
    path.write_text(text[:i] + new_body + text[j:])
    return True


def missing_for(lang: Lang, bucket: str) -> dict[str, Field]:
    target = block_for(lang, bucket)
    if target is None:
        return {}
    path, marker = target
    have = assigned_keys(path, marker)
    return {
        name: field
        for name, field in FIELDS[bucket].items()
        if name not in have and name not in NEUTRAL[bucket]
    }


def coverage(lang: Lang) -> dict[str, tuple[int, int]]:
    out: dict[str, tuple[int, int]] = {}
    for bucket in BUCKETS:
        total = len(FIELDS[bucket])
        if block_for(lang, bucket) is None:
            out[bucket] = (0, total)
        else:
            out[bucket] = (total - len(missing_for(lang, bucket)), total)
    return out


def warn(message: str) -> None:
    print(f"! {message}", file=sys.stderr)


def cmd_audit(args: argparse.Namespace) -> None:
    rows = []
    for lang in LANGS.values():
        cov = coverage(lang)
        assigned = sum(a for a, _ in cov.values())
        total = sum(t for _, t in cov.values())
        rows.append({
            "code": lang.code,
            "lang": lang.name,
            "base": cov["base"],
            "extra": cov["extra"],
            "extra2": cov["extra2"],
            "assigned": assigned,
            "total": total,
            "pct": round(100 * assigned / total, 1),
        })
    if args.json:
        print(json.dumps(rows, indent=2, ensure_ascii=False))
        return
    print(f"{'lang':12} {'base':>11} {'extra':>11} {'extra2':>11} {'total':>13}")
    for row in rows:
        def cell(pair):
            return f"{pair[0]}/{pair[1]}"
        print(
            f"{row['lang']:12} {cell(row['base']):>11} {cell(row['extra']):>11} "
            f"{cell(row['extra2']):>11} {row['assigned']:>5}/{row['total']:<5} {row['pct']:>5}%"
        )


def cmd_check(args: argparse.Namespace) -> None:
    failed = []
    for lang in LANGS.values():
        cov = coverage(lang)
        assigned = sum(a for a, _ in cov.values())
        total = sum(t for _, t in cov.values())
        pct = 100 * assigned / total
        if pct + 1e-9 < args.min:
            failed.append((lang.name, pct))
    if failed:
        for name, pct in failed:
            print(f"{name}: {pct:.1f}% < {args.min}%", file=sys.stderr)
        raise SystemExit(1)
    print(f"all languages at or above {args.min}%")


def cmd_export(args: argparse.Namespace) -> None:
    lang = LANGS[args.lang]
    payload: dict[str, object] = {"lang": lang.code}
    for bucket in BUCKETS:
        if bucket in args.skip:
            continue
        missing = missing_for(lang, bucket)
        if not missing:
            continue
        values = {}
        manual = []
        for name, field in missing.items():
            kind, _, template = extract_template(field)
            if kind == "manual":
                manual.append(name)
            else:
                values[name] = template
        if values:
            payload[bucket] = values
        if manual:
            payload.setdefault("_manual", {})[bucket] = manual
    output = json.dumps(payload, indent=2, ensure_ascii=False)
    if args.out:
        Path(args.out).write_text(output + "\n")
        print(f"wrote {args.out}")
    else:
        print(output)


class QuotaError(RuntimeError):
    """Raised when the translation provider has used its daily allowance."""


class RateLimitError(RuntimeError):
    """Raised when the translation provider asks the caller to slow down."""


def mymemory(texts: list[str], pair: str) -> list[str]:
    query = "\n@@@\n".join(texts)
    url = (
        "https://api.mymemory.translated.net/get?q="
        + urllib.parse.quote(query)
        + "&langpair="
        + urllib.parse.quote(pair)
    )
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
    try:
        with urllib.request.urlopen(request, timeout=40) as response:
            data = json.load(response)
    except HTTPError as exc:
        if exc.code == 429:
            raise RateLimitError("HTTP 429 from MyMemory") from exc
        raise
    if data.get("responseStatus") != 200:
        raise RuntimeError(str(data.get("responseDetails") or data.get("responseStatus")))
    if data.get("quotaFinished"):
        raise QuotaError("daily quota finished")
    translated = data.get("responseData", {}).get("translatedText") or ""
    parts = [part.strip() for part in translated.split("@@@")]
    if len(parts) != len(texts):
        raise RuntimeError(f"batch split mismatch: {len(parts)} != {len(texts)}")
    return parts


def batches(items: list[tuple[str, str]], max_items: int, max_chars: int):
    batch: list[tuple[str, str]] = []
    size = 0
    for item in items:
        length = len(item[1]) + 6
        if batch and (len(batch) >= max_items or size + length > max_chars):
            yield batch
            batch = []
            size = 0
        batch.append(item)
        size += length
    if batch:
        yield batch


def placeholders_ok(field: Field, value: str) -> bool:
    kind, params, _ = extract_template(field)
    if kind != "lambda":
        return True
    return all(f"%{index}$s" in value for index in range(1, len(params) + 1))


def load_cache() -> dict[str, str]:
    if CACHE.exists():
        try:
            return json.loads(CACHE.read_text())
        except Exception:
            return {}
    return {}


def save_cache(cache: dict[str, str]) -> None:
    CACHE.parent.mkdir(parents=True, exist_ok=True)
    CACHE.write_text(json.dumps(cache, indent=2, ensure_ascii=False, sort_keys=True))


def cmd_translate(args: argparse.Namespace) -> None:
    codes = list(LANGS) if args.all else [code.strip() for code in args.lang.split(",")]
    buckets = list(BUCKETS) if args.all_buckets else [
        bucket.strip() for bucket in args.bucket.split(",")
    ]
    cache = load_cache()
    translated_total = 0
    for code in codes:
        lang = LANGS.get(code)
        if not lang:
            warn(f"unknown language {code}")
            continue
        for bucket in buckets:
            if bucket == "extra2":
                lang = ensure_extra2(lang)
            missing = missing_for(lang, bucket)
            if not missing:
                continue
            jobs: list[tuple[str, str]] = []
            done: dict[str, str] = {}
            for name, field in missing.items():
                kind, _, template = extract_template(field)
                if kind == "manual" or template is None:
                    continue
                key = f"{code}|{bucket}|{name}"
                if key in cache:
                    done[name] = cache[key]
                    continue
                if args.limit and len(jobs) >= args.limit:
                    continue
                jobs.append((name, template))
            if not jobs and not done:
                continue
            print(f"{lang.name} {bucket}: {len(jobs)} new, {len(done)} cached")
            for batch in batches(jobs, args.batch, args.max_chars):
                texts = [template for _, template in batch]
                try:
                    results = mymemory(texts, lang.pair)
                except (QuotaError, RateLimitError):
                    raise
                except Exception as exc:
                    warn(f"{lang.name} {bucket} batch failed ({exc}); trying one by one")
                    results = []
                    for template in texts:
                        try:
                            results.append(mymemory([template], lang.pair)[0])
                        except Exception as inner:
                            warn(f"skip {template!r}: {inner}")
                            results.append("")
                        time.sleep(args.delay / 1000.0)
                for (name, source), result in zip(batch, results):
                    if not result:
                        continue
                    field = FIELDS[bucket][name]
                    if not placeholders_ok(field, result):
                        warn(f"{lang.name} {bucket}/{name}: dropped a placeholder, skipped")
                        continue
                    cache[f"{code}|{bucket}|{name}"] = result
                    done[name] = result
                if not args.dry_run:
                    save_cache(cache)
                time.sleep(args.delay / 1000.0)

            if not done:
                continue
            translated_total += len(done)
            if args.dry_run:
                for name, value in done.items():
                    print(f"  {name} = {value}")
                continue
            for bucket_name in {bucket}:
                target = block_for(lang, bucket_name)
                if target is None:
                    continue
                path, marker = target
                have = assigned_keys(path, marker)
                lines = []
                for name, value in done.items():
                    if name in have:
                        continue
                    field = FIELDS[bucket_name][name]
                    try:
                        lines.append(render_entry(field, value))
                    except Exception as exc:
                        warn(f"{lang.name} {bucket_name}/{name}: {exc}")
                if lines:
                    insert_assignments(path, marker, lines)
                    print(f"{lang.name} {bucket_name}: applied {len(lines)}")
    print(f"translated {translated_total} entries")


def cmd_apply(args: argparse.Namespace) -> None:
    payload = json.loads(Path(args.job).read_text())
    code = payload.get("lang") or args.lang
    if not code:
        raise SystemExit("job needs a lang field or --lang")
    lang = LANGS.get(code)
    if not lang:
        raise SystemExit(f"unknown language {code}")
    applied = 0
    for bucket in BUCKETS:
        values = payload.get(bucket) or {}
        if not values:
            continue
        if bucket == "extra2":
            lang = ensure_extra2(lang)
        target = block_for(lang, bucket)
        if target is None:
            warn(f"{lang.name} has no {bucket} block")
            continue
        path, marker = target
        have = assigned_keys(path, marker)
        lines = []
        for name, value in values.items():
            field = FIELDS[bucket].get(name)
            if field is None:
                warn(f"{bucket}.{name} is not a known field")
                continue
            if name in have:
                if not args.force:
                    warn(f"{bucket}.{name} already set, skipped (use --force)")
                    continue
                if not remove_assignment(path, marker, name):
                    warn(f"{bucket}.{name} is multiline, cannot replace automatically")
                    continue
            try:
                lines.append(render_entry(field, value))
            except Exception as exc:
                warn(f"{bucket}.{name}: {exc}")
        if lines:
            insert_assignments(path, marker, lines)
            applied += len(lines)
    print(f"applied {applied} entries for {lang.name}")


def main() -> None:
    global FIELDS
    try:
        sys.stdout.reconfigure(line_buffering=True)
    except Exception:
        pass
    FIELDS = load_fields()
    parser = argparse.ArgumentParser(description="Bitstream i18n workbench")
    sub = parser.add_subparsers(dest="command", required=True)

    audit = sub.add_parser("audit", help="coverage per language")
    audit.add_argument("--json", action="store_true")
    audit.set_defaults(func=cmd_audit)

    check = sub.add_parser("check", help="fail below a coverage threshold")
    check.add_argument("--min", type=float, default=95.0)
    check.set_defaults(func=cmd_check)

    export = sub.add_parser("export", help="write a translation job")
    export.add_argument("--lang", required=True)
    export.add_argument("--out")
    export.add_argument("--skip", nargs="*", default=[], choices=BUCKETS)
    export.set_defaults(func=cmd_export)

    translate = sub.add_parser("translate", help="machine-translate the gaps")
    translate.add_argument("--lang", default="")
    translate.add_argument("--all", action="store_true")
    translate.add_argument("--bucket", default="extra")
    translate.add_argument("--all-buckets", action="store_true")
    translate.add_argument("--batch", type=int, default=8)
    translate.add_argument("--max-chars", type=int, default=400)
    translate.add_argument("--delay", type=int, default=400, help="milliseconds between requests")
    translate.add_argument("--limit", type=int, default=0)
    translate.add_argument("--dry-run", action="store_true")
    translate.set_defaults(func=cmd_translate)

    apply_cmd = sub.add_parser("apply", help="merge a finished job")
    apply_cmd.add_argument("job")
    apply_cmd.add_argument("--lang")
    apply_cmd.add_argument("--force", action="store_true")
    apply_cmd.set_defaults(func=cmd_apply)

    args = parser.parse_args()
    if args.command == "translate" and not args.lang and not args.all:
        parser.error("translate needs --lang or --all")
    try:
        args.func(args)
    except (QuotaError, RateLimitError) as exc:
        print(
            f"! {exc}; applied what was translated so far, rerun later to resume",
            file=sys.stderr,
        )
        raise SystemExit(2)
    except BrokenPipeError:
        # e.g. `audit | head`; stop quietly instead of printing a traceback.
        try:
            sys.stdout.close()
        except Exception:
            pass
        raise SystemExit(0)


if __name__ == "__main__":
    main()