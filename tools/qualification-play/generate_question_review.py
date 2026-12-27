"""Generate the human review sheet from the qualification JSON files."""

import argparse
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTENT = ROOT / "content" / "qualifications"
APPS = ("pollution-study", "energy-manager")

INTRO = """# 公開前の問題確認一覧

この一覧は資格データの JSON から生成しています。確認結果は一覧のコピーに記録してください。
リポジトリのルートで `python3 tools/qualification-play/generate_question_review.py` を実行すると一覧を作り直せます。
`--check` を付けると、再生成した内容と現在の一覧を比較できます。

## 確認と verified への更新

1. 問題文の前提、数値・単位、選択肢または解答群、正答の一意性、解説を確認する。空欄問題は、すべての空欄と選択肢の再使用条件も確認する。
2. 試験実施団体が公開する過去問と、文章、数値や選択肢の組み合わせ、設問の構成が似すぎていないか確認する。共通する専門用語や公式と、表現や構成の類似は分けて確認する。結果と照合先・根拠をコメント欄に記録し、確認者と日付を記入する。
3. 内容と類似の確認を両方終え、指摘を解消した問題だけ、各資格の下に示す JSON で問題 ID を検索し、対象の `reviewStatus` を `"draft"` から `"verified"` に変更する。修正した問題は修正後の内容で確認する。
4. 一覧を再生成してステータスを確認する。公開用ビルドで、確認済みの問題だけが収録されていることを確認する。

"""


def append_choices(lines, question):
    choices = question["choices"]
    for number, choice in enumerate(choices, start=1):
        lines.append(f"{number}. {choice}")
    answer = question["correctAnswer"]
    if type(answer) is not int or not 0 <= answer < len(choices):
        raise ValueError(f"{question['id']}: invalid correctAnswer")
    lines.extend(["", f"**正答**　{answer + 1}. {choices[answer]}"])


def append_blanks(lines, question):
    groups = question["answerGroups"]
    blanks = sorted(question["blanks"], key=lambda blank: blank["number"])
    options = {}
    for group in groups:
        group_id = group["id"]
        targets = "、".join(
            f"空欄{blank['number']}" for blank in blanks if blank["groupId"] == group_id
        )
        reuse = "再使用可" if group.get("allowReuse", False) else "再使用不可"
        lines.append(f"- 解答群 `{group_id}`（{targets}、{reuse}）")
        for option in group["options"]:
            option_id = option["id"]
            options[group_id, option_id] = option["text"]
            lines.append(f"  - `{option_id}`　{option['text']}")

    lines.extend(["", "**正答**", ""])
    for blank in blanks:
        correct = blank["correctOptionId"]
        group_id = blank["groupId"]
        lines.append(f"- 空欄{blank['number']}　`{correct}`　{options[group_id, correct]}")


def append_question(lines, question):
    is_blank = question.get("type") == "blank"
    if "type" in question and not is_blank:
        raise ValueError(f"{question['id']}: unknown question type")
    prompt = re.sub(r"\{\{([0-9]+)\}\}", r"［空欄\1］", question["prompt"])
    explanation = "\n\n".join(question["explanation"].splitlines())
    lines.extend([
        f"#### {question['id']}", "",
        f"{'空欄問題' if is_blank else '五択問題'} · `{question['reviewStatus']}`", "",
        prompt, "",
        "**解答群**" if is_blank else "**選択肢**", "",
    ])
    if is_blank:
        append_blanks(lines, question)
    else:
        append_choices(lines, question)
    lines.extend([
        "", "**解説**", "", explanation, "",
        "**確認欄**", "",
        "- [ ] 内容の正しさ（問題文・選択肢・正答・解説）",
        "- [ ] 過去問との類似を確認",
        "- 確認者：＿＿＿＿",
        "- 日付：＿＿＿＿（YYYY-MM-DD）",
        "- コメント・照合先：＿＿＿＿", "",
    ])


def generate(app, sources):
    config_path = app / "src/main/assets/study_app.json"
    config = json.loads(config_path.read_text(encoding="utf-8"))
    lines = [INTRO.rstrip(), ""]
    seen_ids = set()
    for qualification_id in config["qualificationIds"]:
        path = sources[qualification_id]
        qualification = json.loads(path.read_text(encoding="utf-8"))
        questions = qualification["questions"]
        category = qualification["examCategory"]
        source_link = path.relative_to(ROOT).as_posix()
        lines.extend([
            f"## {qualification['name']}（{category}）", "",
            f"問題数：{len(questions)}問（空欄問題は大問単位）", "",
            f"元データ：[{path.name}](../../{source_link})", "",
        ])
        remaining = {question["id"] for question in questions}
        if len(remaining) != len(questions) or seen_ids.intersection(remaining):
            raise ValueError(f"{path.name}: duplicate question ID")
        seen_ids.update(remaining)
        for subject in qualification["subjects"]:
            lines.extend([f"### {subject['name']}", ""])
            subject_questions = [
                question for question in questions if question["subjectId"] == subject["id"]
            ]
            if not subject_questions:
                lines.extend(["確認対象の問題はありません。", ""])
            for question in subject_questions:
                remaining.remove(question["id"])
                append_question(lines, question)
        if remaining:
            raise ValueError(f"{path.name}: unknown subject for {sorted(remaining)}")
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Check the sheet without writing it")
    args = parser.parse_args()
    sources = {}
    for path in sorted(CONTENT.glob("*/*.json")):
        if path.stem in sources:
            raise ValueError(f"Duplicate qualification file: {path.name}")
        sources[path.stem] = path
    for module in APPS:
        app = ROOT / "apps" / module
        output = ROOT / "docs" / module / "question-review.md"
        generated = generate(app, sources)
        if args.check:
            if not output.exists() or output.read_text(encoding="utf-8") != generated:
                parser.exit(1, f"{output.relative_to(ROOT)} differs from the qualification JSON output\n")
        else:
            output.parent.mkdir(parents=True, exist_ok=True)
            output.write_text(generated, encoding="utf-8")


if __name__ == "__main__":
    main()
