# Public launch preparation

## Status

The landing page is a local preview at `/landing.html`. It describes the current prototype and local editors. Public release remains blocked. The page and application default to `noindex`, and `robots.txt` disallows crawling.

The landing page uses a real Paper sample screenshot with a visible illustration caption. Its layout places the workspace beside the introduction and stacks them on narrow screens. The page uses semantic headings, a skip link, visible focus, and responsive text. The studio sections describe the limits of each workflow.

## Prepare search metadata

The static page provides a title, description, Open Graph fields, and a social image. No public domain has been supplied. The checked-in sitemap has no URLs. The social URLs are relative in the preview.

After the owner approves a public origin and release, build the frontend and prepare metadata in the built directory. Replace the example origin with the approved HTTPS origin.

```powershell
Set-Location frontend
npm run build
node scripts/prepare-public-metadata.mjs https://your-origin.example dist
```

The command keeps indexing disabled. The optional `--allow-indexing` argument adds only the landing page to the sitemap and permits crawling of that page. Use the option only after release and indexing approval. Start from a fresh build for each run.

The generated sitemap excludes account and project pages. The script adds a canonical link and absolute social URLs. It does not configure hosting, TLS, redirects, or access control. Verify the public page, image, robots rules, canonical URL, and sitemap on the approved host before submitting the sitemap to search services.

## Launch checks

- Confirm the actual domain, operator, contact details, hosting region, and audience.
- Review the [privacy draft](PRIVACY_POLICY_DRAFT.md) and [terms draft](TERMS_OF_SERVICE_DRAFT.md) with qualified counsel.
- Resolve the release gates in [project status](PROJECT_STATUS.md). Obtain explicit authorization for production.
- Verify the hosted page with keyboard navigation, screen readers, narrow viewports, and a social preview debugger.
- Replace prototype wording only when the corresponding public workflow is verified.
- Monitor indexing and search queries after launch. No ranking or AI citation outcome is guaranteed.

## Search topics

Use the landing page to answer what MAKERVERSE is and which studios exist. Use the user guide for how to inspect a Paper sample, calculate a Book layout, and check Brick connections. Keep descriptions of saving and exports tied to the available local editors.

Google recommends helpful content and descriptive page titles. Its guidance does not require special AI markup for AI search features. See [Google's developer SEO guide](https://developers.google.com/search/docs/fundamentals/get-started-developers) and [AI features guidance](https://developers.google.com/search/docs/fundamentals/ai-optimization-guide).
