# Review Guidelines

- Mirror every fix into COG-GTM/demos-coghealth-ehr-combined as a parallel PR under demos-coghealth-ehr-api/, using the same title. The two trees have diverged, so adapt the change to that tree instead of copying files over.
- When the vulnerable package is a frontend/npm dependency, check the sibling web app too: both standalone COG-GTM/demos-coghealth-ehr-web and combined/demos-coghealth-ehr-web. Fix it there or link a tracking PR. Do not count the old unmerged web branch devin/1778768222-fix-vite-rollup-cves as a fix: it only reaches vite 7.3.3.
- In the root-cause section, state where the vulnerable feature is reachable in this system, with file:line. This repo's frontend/ is the unmodified Vite starter served on localhost. The network-exposed dev server is the web app launched by the combined repo.
- For npm fixes: raise the floor of the package.json range to the lowest patched version in the same major. Keep the lockfile diff to that package. Make sure every dependent package dedupes to the single patched version.
- Report the frontend checks CI actually runs, plus the checks that are already broken, as before/after numbers. Never claim `npm run build` or `npm run lint` passes: both fail on main. Use `npx vite build`, and show that the `tsc -b` error count does not change.
- Put regression tests where the tooling treats them as tests. Frontend: under frontend/src/test/ or named *.test.tsx (a *.test.ts outside src/test/ is scanned as production source by Sonar). Backend: under src/test/java.
- Frontend upgrades must keep working on Node 20, the version every CI in this system uses. Do not pick a version whose engines.node drops 20.19.
- Backend fixes stay on Spring Boot 2.7.x and Java 11. Patch a transitive or Boot-managed library by overriding its Boot version property in <properties>, as jackson-bom.version does. Do not bump the parent major, java.version or the compiler release.
- If a fix changes HAPI (hapi.version / hapi.fhir.version) or Jackson, run the interface-contract suite yourself and report it. PR CI skips that suite unless files under src/main/resources/interfaces/ change.
- If a fix bumps the PostgreSQL JDBC driver or Flyway, start the app against demos-coghealth-ehr-data's Postgres 14, overriding DB_* as the defaults do not match. Flyway V1-V3 must migrate or validate cleanly.
- Code-level fixes in PHI paths must keep or add audit logging and must not log SSN or full identifiers. Do not reuse patterns from the legacy package in the fix.
