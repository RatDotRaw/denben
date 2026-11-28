# Website TODO - Dad's Electrician & Handyman Business

## PHASE 1: THE MVP (Launch Goal)
*Rule: Do not touch Phase 2 until every box here is checked and the site is live.*

### 1. Cleanup & Astro Setup
- [ ] Strip out unused blog boilerplate (remove `/blog` links from nav, delete demo posts, remove RSS/tag pages if not needed).
- [ ] Set up a clean global `Layout.astro` with a sticky header (Logo/Name + Nav links + prominent "Call Now" button).
- [ ] Build a clean `Footer.astro` with contact info, service area, VAT/company registration number, and copyright.
- [ ] Configure mobile responsiveness (test on phone—most local searches happen on mobile).

### 2. Content Gathering
- [ ] Write down his exact list of electrical & handyman services.
- [ ] Confirm his exact service radius (list of towns/postcodes).
- [ ] Get 1 good, friendly photo of him for the About page.
- [ ] Get 3–5 real photos of past work (clean fuse boxes, installed lighting, mounted TVs).
- [ ] Ask 2–3 past happy clients for a 2-sentence testimonial.

### 3. Page Implementation
- [ ] **Home (`/`):**
  - [ ] Finish Hero section (Headline, subheadline, primary CTA button).
  - [ ] Add "Top Services" summary grid.
  - [ ] Add Trust Bar (Licensed/Certified, Local, Fair Pricing) + Testimonials.
- [ ] **Services (`/services`):**
  - [ ] Categorize into "Electrical Work" and "General Handyman & Odd Jobs".
  - [ ] Add a "No job too small" reassurance note.
- [ ] **About (`/about`):**
  - [ ] Add Dad's photo, short bio, and qualifications/certifications.
- [ ] **Contact (`/contact`):**
  - [ ] Add clickable `tel:` link and `mailto:` link.
  - [ ] Add WhatsApp click-to-chat link (`https://wa.me/...`).
  - [ ] Wire up contact form using a free backend (Formspree, Web3Forms, or Netlify Forms—don't build a custom backend).

### 4. Pre-Launch & Deployment
- [ ] Add basic SEO meta tags (`<title>`, `<meta description>`) tailored to local keywords (e.g., "Electrician in [Town]").
- [ ] Add a simple favicon (e.g., a lightning bolt or his initials).
- [ ] Test the contact form end-to-end to make sure emails arrive in his inbox.
- [ ] Buy domain name and connect to hosting (Netlify, Vercel, or Cloudflare Pages).

---

## PHASE 2: NICE-TO-HAVES (Post-Launch)
*Only tackle these after the site is live and bringing in calls.*

- [ ] **Project Gallery (`/projects`):** Repurpose Astro's Markdown collection to showcase "Before & After" jobs with photos.
- [ ] **Google Business Profile:** Create/claim his Google Maps listing and link the new website to it (highest ROI for local trades).
- [ ] **FAQ Section:** Add common questions (e.g., *"Do you charge a call-out fee?"*, *"Are you insured?"*).
- [ ] **Local SEO Polish:** Add LocalBusiness JSON-LD schema markup in the `<head>`.
- [ ] **Analytics:** Add privacy-friendly, lightweight analytics (like Plausible, Umami, or Cloudflare Web Analytics).

---

## Anti-Burnout Rules
1. **No custom CSS frameworks from scratch:** Use Tailwind or simple scoped Astro CSS—keep it simple.
2. **No custom form backend:** Use Web3Forms or Netlify Forms so you don't maintain server code.
3. **Done > Perfect:** A live site with 4 simple pages beats a localhost masterpiece nobody sees.