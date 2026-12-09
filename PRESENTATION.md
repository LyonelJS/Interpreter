# Final Project Presentation — DSL Interpreter

**Compilation Techniques (Odd 2026)**  
Gunakan file ini sebagai kerangka slide (satu `##` ≈ satu slide) dan naskah demo.

---

## Slide 1 — Title

- **Judul:** Indentation-Based DSL Interpreter
- **Mata kuliah:** Compilation Techniques — Final Project
- **Anggota:** _(nama / NIM)_
- **Pembimbing:** Tri Budiono

**Naskah pembuka (30 detik):**  
Kami membangun interpreter untuk bahasa mini berbasis indentasi: sumber teks di-lex, di-parse ke AST, lalu dieksekusi. Aplikasi ini mendemonstrasikan prinsip desain compiler pada masalah nyata—menjalankan program DSL dari handout kursus.

---

## Slide 2 — Problem statement

**Masalah:** Menjalankan program bertuliskan bahasa khusus (arithmetic, list, OOP, input) tanpa mengandalkan Python bawaan.

**Persyaratan fungsional (ringkas):**

- Lexing dengan `INDENT` / `DEDENT`
- Parsing statement & expression
- Runtime: variabel, fungsi, class, list API, `input()`

**Dataset uji:** `Interpreter Test2/examples/*.dsl` (5 program, hasil golden file)

---

## Slide 3 — Architecture

```mermaid
flowchart LR
  SRC[Source text] --> LEX[Lexer]
  LEX --> TOK[Token stream]
  TOK --> PAR[Recursive-descent Parser]
  PAR --> AST[AST]
  AST --> INT[Tree-walking Interpreter]
  INT --> OUT[stdout / GUI console]
```

**Komponen Java:** `Lexer` · `grammar/DSL.ebnf` · `GrammarParser` / `Parser` · `AstKind` + node classes · `Interpreter` · `Main` (GUI: **Lex**, **Parse**) · `RunTests` (12/12)

---

## Slide 4 — Lexing algorithm

**Algoritma:** Single-pass scanner + indent stack

| Aspek | Detail |
|--------|--------|
| Waktu | O(n) karakter |
| Indentasi | Setelah newline, hitung spasi/tab → push/pop stack |
| Keyword | HashMap |
| Komentar | `//` sampai akhir baris |

**Keputusan desain:** Token `NEWLINE` eksplisit agar parser selaras dengan gaya Python.

---

## Slide 5 — Parsing algorithm

**Algoritma:** Recursive descent + precedence climbing (level terpisah)

`logicOr → logicAnd → equality → comparison (termasuk in) → term → factor → unary → primary`

- **Symbol table** bertingkat untuk variable / function / class
- **Semantic check:** class vs call, duplikasi deklarasi, target assignment sah

**Kompleksitas:** O(t) token, ruang O(kedalaman scope + ukuran AST)

---

## Slide 6 — Runtime design

- **Environment** berantai (closure untuk fungsi, `this` untuk method)
- **List** = `ArrayList` + method bawaan `append`, `remove`, `pop`, `size`
- **Class** = `ClassValue` + `init` constructor
- **Return** via exception `Return` (control flow keluar dari call)

---

## Slide 7 — Implementation highlights

| Fitur | Status |
|--------|--------|
| Slice list | ✓ |
| Operator `in` (if / while / expr) | ✓ |
| Kelas & accumulator demo | ✓ |
| Grocery + `input()` | ✓ (GUI + stdin headless) |
| Regression tests | ✓ 6/6 |

**Teknologi:** Java 17+, Swing GUI, tanpa library eksternal

---

## Slide 8 — Evaluation

**Prosedur:**

```bash
cd Interpreter\ Test2
bash build.sh
java -cp "out/production/Interpreter Test2" RunTests
```

**Hasil (terakhir dijalankan):** **6/6 passed**

| Test | Cakupan |
|------|----------|
| lists.dsl | PDF bagian list & matrix |
| loops.dsl | for / foreach / while |
| membership.dsl | operator `in` |
| accumulator.dsl | OOP + flag |
| grocery.dsl | input + menu |
| strings.dsl | escape sequences |

**Non-trivial:** nested list, class state, interactive stdin script

---

## Slide 9 — Complexity analysis (summary)

| Fase | Waktu | Ruang |
|------|--------|--------|
| Lex | O(n) | O(depth indent) |
| Parse | O(t) | O(AST) |
| Interpret | O(langkah eksekusi) | O(depth panggilan + env) |

Struktur data: `ArrayList`, `HashMap` — lookup rata-rata O(1).

---

## Slide 10 — Demo script (live, ~3 menit)

1. **Buka GUI:** `java -cp "out/production/Interpreter Test2" Main`
2. **Starter program** → **Run** → tunjukkan output angka & loop
3. **Dropdown Load example** → `lists.dsl` → Run → slice & matrix
4. **Load example** → `accumulator.dsl` → tunjukkan class
5. **Load example** → `grocery.dsl` → input interaktif di console (1 → item → 2 → 3 → 4)
6. *(Opsional)* sengaja typo → status bar **Error at line N**, caret pindah
7. **Lex** / **Ctrl+Shift+L** → tunjukkan token stream ke dosen
8. **Open / Save** + **Ctrl+S**, **Ctrl+Enter** run
9. Highlighting syntax di editor (tanpa plugin)

**Backup jika GUI gagal:** tampilkan output `RunTests` di terminal

---

## Slide 11 — Known limitations & future work

- **Stop** membatalkan loop & `input()` (thread interrupt + `ExecutionCancelled`)
- Demo Stop: load `manual_long_loop.dsl` → Run → Stop
- Tidak ada type checker statis / bytecode VM
- Error recovery: fail-fast (satu error pertama)
- IDE: highlight syntax terbatas (editor plain text)

**Future:** bytecode compiler phase, LSP, richer stdlib

---

## Slide 12 — Conclusion

Interpreter memenuhi requirement inti compilation techniques: **lexer + parser + evaluator** dalam aplikasi desktop, dengan **evaluasi terulang 5/5**.

Terima kasih — **Q&A**

---

## Appendix A — Q&A preparation

| Pertanyaan mungkin | Jawaban singkat |
|---------------------|------------------|
| Kenapa tidak pakai ANTLR/Yacc? | Belajar implementasi manual; kontrol penuh atas indent & semantics |
| Bagaimana indentasi? | Lexer ubah leading spaces jadi INDENT/DEDENT token |
| Bagaimana scoping? | Linked `Environment` + closure di `Function` |
| Beda parser vs interpreter error? | Parser: syntax/semantic saat parse; Interpreter: runtime (index bounds, div0) |
| Plagiarisme / AI? | _(isi deklarasi tim)_ |

---

## Appendix B — Milestone checklist (administrative)

- [ ] Proposal (Week 10)
- [ ] Milestone presentation (Week 11)
- [ ] Final slides (dari outline ini)
- [ ] `PROJECT_REPORT.md` → Word
- [ ] Video ≤ 5 menit (rekam demo script slide 10)
- [ ] Link Git di LMS

---

## Appendix C — Rubric mapping (self-assessment)

| Kriteria DOCX | Posisi tim |
|---------------|------------|
| Interestingness | Interpreter DSL + dataset contoh kursus |
| Algorithms suited | Scanner + recursive descent sesuai masalah |
| Quality | GUI + tests + README; dokumentasi kode bisa ditingkatkan |
| Difficulty | Implementasi majority sendiri (Java) |
| Documentation | README + report draft + file presentasi ini |
