# Publishing a blog article

The blog is a set of static pages built by a script. There is no database and no CMS: nothing to log in to, nothing to patch, and the pages load as plain files.

## Add an article

1. Open `tools/site/articles.py` and add one new dictionary at the **top** of `ARTICLES` (copy the newest one as a model).
2. Required fields: `slug`, `lang` (`en` or `ur-Latn`), `category` (one of the slugs in `CATEGORIES`), `date` and `date_human`, `main_keyword`, `title` (60 characters at most, contains the main keyword), `desc` (155 at most), `h1`, `card` (one-line summary for the list), `img` and `img_alt`, `intro` (contains the main keyword), `body` (HTML using h2 and h3), `faq` (list of question and answer pairs), `sources` (list of name and URL pairs), `keywords`.
3. Optional: `updated` and `updated_human` (shows "Updated" and sets `dateModified`), `infographic` (image shown under the featured image), `alt` (slug of the same article in the other language, for hreflang).
4. Run `python3 tools/site/blog.py` from the repository root.

That one command rebuilds the blog list, the category pages, every article, the Markdown copies, the RSS feed, `questions.html`, the home page and `sitemap.xml`. The build stops with an error if the title or description is too long or the main keyword is missing.

Facts must come from a source you list. Do not invent statistics, prices, quotes or testimonials. If a fact is not sourced, say "check the official source".

## Categories

Edit `CATEGORIES` in `articles.py`. A category page and its filter button appear automatically as soon as one article uses it, so no empty pages are published.

## Publish

Upload the files that changed (see `git status`) to `public_html` on knowlixa.com with the same paths, then submit `sitemap.xml` in Google Search Console.

## Check before publishing

- `python3 tools/site/blog.py` finishes with "ok".
- Open the new page at 360 px and 1280 px wide: no sideways scrolling, image shows, links work.
- Run `python3 server/tests/test_server.py` if any `server/site` file changed.
