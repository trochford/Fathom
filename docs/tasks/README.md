# Task files

Each file in this directory is a task specification for a pull request. The kickoff prompt at the top of each file is designed to be pasted directly to Claude Code.

## Every pull request that changes views

Before opening a pull request that changes anything in `views/`, complete the following browser check and attach the results to the pull request description.

### Commands

```sh
cd views
pnpm test          # all tests must pass
pnpm tsc --noEmit  # TypeScript must compile clean
```

### Browser check at 1024 × 768

Run the core and views locally (see `deploy/offline/runbook.md`), open the page in a browser at 1024 × 768, and verify:

- [ ] The four verdict labels in the plan table can be read (not invisible against their badge background).
- [ ] The two bars on the ruled-out card differ visibly in length.
- [ ] "Full claim record" opens the Evidence tab with C-001 highlighted; "Back to the finding" returns to the opening tab.
- [ ] The Evidence tab shows three named sources and the claim ID in plain view.
- [ ] Disclosure controls ("Technical detail", "Assumptions behind this finding…") look clickable, not disabled.
- [ ] Verdicts and figures are unchanged from the previous deployment.

### Screenshots

Attach screenshots of:
1. The opening tab (What can be ruled out) at 1024 × 768.
2. The Evidence tab with C-001 visible.

If you cannot open a browser or take screenshots, say so explicitly at the top of the pull request so Tim knows to run this check before merging.
