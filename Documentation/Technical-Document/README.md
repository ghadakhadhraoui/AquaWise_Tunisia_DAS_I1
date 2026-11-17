# Technical report files

Validation-1.md is the readable content source. Validation-1.tex is the editable LaTeX deliverable and requires architecture.png alongside it. It was compiled successfully using Tectonic 0.17.0.

```powershell
cd Documentation/Technical-Document
tectonic Validation-1.tex
```

Run that command in a separate output copy if you want to preserve the supplied PDF. Validation-1.pdf is the reviewed eight-page ReportLab layout of the same content. Compiling the supplied LaTeX source produces an eleven-page layout. Both contain the same subject, service models, contracts, communications, planning and submission material.

The full diagrams remain readable in SVG under Documentation/Diagrams. The diagram embedded in the report is an overview. Runtime evidence is in Documentation/VERIFICATION.md and open design decisions are in Documentation/REFERENCE-DECISIONS.md.
