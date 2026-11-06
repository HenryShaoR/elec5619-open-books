import test, { after } from "node:test";
import assert from "node:assert/strict";
import { createElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { MemoryRouter } from "react-router-dom";
import { createServer } from "vite";

const server = await createServer({
  server: { middlewareMode: true, hmr: false, ws: false },
});
after(() => server.close());
const { SellTicketsPanel } = await server.ssrLoadModule(
  "/src/components/tickets/SellTicketsPanel.tsx",
);

const ticket = {
  id: 11,
  type: "SELL",
  state: "OPEN",
  resolution: null,
  subject: "Sell: Dune",
  isbn: "9780441172719",
  price: 25,
  updatedAt: "2026-11-06T00:00:00Z",
};

function render(tickets, props = {}) {
  return renderToStaticMarkup(
    createElement(
      MemoryRouter,
      null,
      createElement(SellTicketsPanel, {
        tickets,
        loading: false,
        error: "",
        onRefresh() {},
        ...props,
      }),
    ),
  );
}

test("pending sell tickets appear before an inventory listing exists", () => {
  const html = render([{ ...ticket, listingId: null }]);
  assert.match(html, /Sell: Dune/);
  assert.match(html, /href="\/tickets\/11"/);
  assert.match(html, /Pending approval/);
  assert.match(html, /1 total · 1 pending approval/);
  assert.match(html, /9780441172719/);
  assert.match(html, /\$25\.00/);
  assert.doesNotMatch(html, /You have no sell tickets/);
});

test("drafts and closed decisions appear alongside pending requests, excluding other ticket types", () => {
  const html = render([
    ticket,
    { ...ticket, id: 12, state: "DRAFT", subject: "My draft" },
    {
      ...ticket,
      id: 13,
      state: "CLOSED",
      resolution: "APPROVED",
      sellerPayment: { amount: 25, status: "SUCCEEDED" },
    },
    { ...ticket, id: 14, state: "CLOSED", resolution: "REJECTED" },
    { ...ticket, id: 15, state: "CLOSED", resolution: "CANCELLED" },
    { ...ticket, id: 16, type: "REFUND", subject: "Unrelated refund" },
  ]);
  assert.match(html, /5 total · 1 pending approval/);
  assert.match(html, /Continue draft/);
  assert.match(html, /Approved/);
  assert.match(html, /Rejected/);
  assert.match(html, /Cancelled/);
  assert.match(html, /Seller transfer: \$25\.00 · SUCCEEDED/);
  assert.doesNotMatch(html, /Unrelated refund|\/tickets\/16/);
});

test("empty, loading, and failed requests have distinct states", () => {
  assert.match(render([]), /You have no sell tickets yet/);
  assert.match(
    render([ticket], { loading: true }),
    /Loading your sell tickets/,
  );
  const failed = render([], { error: "Server unavailable" });
  assert.match(failed, /role="alert"/);
  assert.match(failed, /Server unavailable/);
  assert.doesNotMatch(failed, /You have no sell tickets|0 pending approval/);
});
