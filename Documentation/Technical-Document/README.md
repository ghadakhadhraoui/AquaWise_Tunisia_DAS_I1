# Technical report files

Validation-1.md is the readable content source. Validation-1.tex is the editable LaTeX report. Validation-1.pdf is compiled directly from that LaTeX source using Tectonic. Keep architecture.png alongside the .tex file.

```powershell
cd Documentation/Technical-Document
tectonic Validation-1.tex
```

The embedded overview describes the adopted architecture. The separately supplied global PNG remains unchanged and has the differences disclosed in the report. Full class diagrams and contracts are in the neighboring directories. The final presentation is managed externally and was not modified.

Prior application test evidence applies to the local migration checkout as described in ../VERIFICATION.md. This report publication contains no application changes.
