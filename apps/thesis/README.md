# thesis

LaTeX source of the thesis and the scripts behind its result figures.

| Path | Content |
|---|---|
| `latex/main.tex` | Main document |
| `latex/chapter/` | One file per chapter, plus front and back matter |
| `latex/figures/` | TikZ figures; `results_questionnaire.tex`, `profile_similarity.tex` and `pool_durations.tex` are generated |
| `latex/images/` | Screenshots and logo |
| `latex/literatur.bib` | Bibliography |
| `analysis/make_figures.py` | Generates the data figures in `latex/figures/` |
| `analysis/slider_profiles.py` | Offline analysis of the Slider profiles (Discussion); reads the local database |

## Build

Requires TeX Live (`latexmk`, `texlive-latex-extra`, `texlive-lang-german`, `texlive-bibtex-extra`, `texlive-science`, `texlive-fonts-recommended`) and `pygmentize`.

```bash
cd latex && latexmk main.tex   # output: latex/build/main.pdf
```

The registration form after the title page contains personal data and is not part of the repository; the PDF builds without it.

## Figures

Run from the repository root:

```bash
python apps/thesis/analysis/make_figures.py
python apps/thesis/analysis/slider_profiles.py   # needs psycopg, numpy and the local database
```
