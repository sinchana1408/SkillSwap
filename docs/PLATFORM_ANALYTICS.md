# Platform analytics

The dashboard uses SQL counts. Registered and active accounts, suspended accounts, categories, active skills, and teaching and learning records are current totals. Pending reports include the entire open and under-review queue. New registrations, exchange and session status counts, published reviews and resolved reports are filtered by creation time in the selected UTC window.

The analytics endpoints group registrations and exchange creation by UTC date, session completions by completion date, and exchange, session and report records by status. Skill charts rank teaching and learning assignments created in the window. Review ratings group published reviews by star value. Results contain aggregate labels and counts only.

The default window is the last 30 UTC calendar days including today. Presets accept 7, 30 or 90 days. Custom windows use inclusive `from` and exclusive `until` dates, with a maximum of 366 days. Days without activity are omitted. Chart.js renders trends and distributions with expandable data tables and empty states. Small aggregate counts can still reveal activity on a small installation, so public analytics would require disclosure controls.

