# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

React + Vite + TypeScript in `frontend/` (same repo as the backend). The HTTP client and types are generated with
orval from `docs/openapi.json`, never written by hand. In development the Vite proxy forwards to the Spring Boot API on
`localhost:8080`, so CORS is only needed for deployment.

## Users

Groups of friends aged roughly 20–30, in Spain, who want to put money together for a gift, a trip or a shared expense.
Two roles inside each pot:

- **Organizer** (the group's creator): creates the pot with a goal, shares the invitation code, and confirms or rejects
  the contributions friends report.
- **Friend** (member): joins with the invitation code, reports a contribution (Bizum or cash) and marks it as paid, then
  checks how full the pot is.

Everyone needs an account (email + password). The interface is in Spanish.

## Product Purpose

Chip In replaces the "¿quién ha pagado ya?" WhatsApp thread: one place where the group sees the goal, who has chipped in
and what is still waiting for confirmation. Success is a pot that reaches its goal without anyone keeping a spreadsheet,
and an organizer who can confirm payments in seconds.

## Positioning

A pot between friends, not a payment product. Money does not move through Chip In: friends pay each other by Bizum or
cash, and the app records and confirms it. Optionally the pot links an Amazon gift and tracks its price, so the group
knows when it is cheaper to buy.

## Operating Context

- Mostly used on the phone, from a link or code shared in a group chat, in short visits: "how much is in the pot?",
  "I've just sent my Bizum".
- The organizer also uses it on desktop, where confirming many contributions at once matters; desktop has its own layout
  (sidebar, two-column pot detail, a table for confirming contributions), not a stretched phone screen.
- First real audience: the in-class demo on 2026-12-09 (projector, desktop), course project for EnServ.

## Capabilities and Constraints

In scope for the demo (v1):

- Register, log in, log out. JWT access token in `Authorization` (15 min) and refresh token in the `Refresh-Token`
  header (7 days, rotated on refresh via `POST /refresh-tokens`); login is `POST /tokens` → `204` with both headers.
- My pots (`GET /usuarios/{id}/grupos`, paginated), create a pot (name, description, required goal amount, optional
  deadline), join with an invitation code, pot detail with members.
- Contributions: report one (`Idempotency-Key` header required; a member can contribute several times; amount does not
  have to match a quota), mark it as paid (only the contributor), confirm or reject (only the organizer).
  Manual flow: `PENDIENTE → MARCADA_PAGADA → CONFIRMADA / RECHAZADA` (final states).
- Pot states, changed by hand by the organizer, forward only: `ABIERTO → CERRADO → COMPLETADO`. `CERRADO` accepts no new
  members or contributions but existing ones can still be resolved; `COMPLETADO` requires no unresolved contributions and
  is final. Reaching the goal changes nothing automatically.
- The collected total (`totalRecaudado`) is computed by the server from confirmed contributions and always shown with the
  pot.
- Linked gift (`/grupos/{id}/regalo`): URL and price set by the organizer; price history (read-only, written by the
  server); per-user price alerts with a threshold, which "fire" by setting a date (no push notifications — the user sees
  it in their alerts). A daily scheduler updates Amazon prices (kwery API or a simulated provider for the demo).
- Errors arrive as RFC 7807 Problem Details; `401` vs `403` are distinct; only members can see a pot.

Out of scope / undecided:

- Stripe payments: out of the UI entirely (backend flow pending, optional). Only Bizum/cash.
- Not in v1: editing or deleting the account, assigned quotas per member (`cuotaAsignada`), expelling members. The API
  supports them; they can come later.
- No notifications of any kind.

Terminology (Spanish UI): bote, organizador, aportación, pendiente / marcada como pagada / confirmada / rechazada, código
de invitación, regalo, alerta de precio.

## Brand Commitments

Binding decisions given by the user at init (recorded, not expanded):

- Name: **Chip In**. Tone: close and warm, between friends; never bank or fintech. Must be recognizable and must not look
  AI-generated.
- Palette "Tomate y papel".
  Light: background `#F6F1E7`, surface `#FFFDF8`, ink `#1F1B16`, secondary text `#6B6155`, lines `#E3D9C8`,
  tomato `#E4572E` (accent/coins), button `#C9441F` with white text, mustard `#F2B134` for pending states.
  Dark: background `#17140F`, surface `#221E17`, text `#F3EBDD`, secondary `#B3A794`, lines `#3A3328`, tomato `#FF7A52`
  with dark text.
- Type: Bricolage Grotesque for headings and figures (tabular numerals); Instrument Sans for body text.
- Signature element: the pot is a jar that fills up. Confirmed contributions are coins with each friend's initial inside
  the jar; pending ones wait on top of the lid with a dashed border. The big figure ("74 € de 120 €") leads the screen.
- Light and dark themes, following the system preference.

## Evidence on Hand

- API contract: `docs/openapi.json`; schema: `docs/modelo-datos.dbml`; design decisions: `DECISIONS.md`.
- Seed data (`src/main/resources/sql/`): users 1–3 (password `1234`), group 1 with code `DEMO2026`, four contributions
  from one user, one per state (30 € collected).
- No logo, illustrations, photos, testimonials or real users exist. Do not invent them.

## Product Principles

1. **The pot first.** How much is in, out of how much, answers the most common visit; everything else is secondary.
2. **Friends, not finance.** Copy and flows speak like the group chat, not like a bank: no account numbers, no
   transaction jargon.
3. **Pending is visible, not hidden.** What has been promised but not confirmed is always shown distinctly from what is
   confirmed, for both the friend and the organizer.
4. **The organizer's job is quick.** Confirming or rejecting a contribution is one obvious action, in bulk-friendly form on
   desktop.
5. **The API is the truth.** The UI never invents states, totals or rules the backend doesn't have; generated types keep
   it honest.

## Accessibility & Inclusion

WCAG 2.2 AA in both light and dark themes: AA contrast (the mustard pending state and tomato accents must be checked
against their backgrounds, never carry meaning by color alone), full keyboard use, screen-reader labels for the jar and
coins (the figure and the list of contributions are the accessible source of truth), and `prefers-reduced-motion`
respected.
