import test from "node:test";
import assert from "node:assert/strict";
import { purchaseTicketAction } from "../src/utils/ticketActions.ts";

const book = {
  bookTitle: "Dune",
  isbn13: "9780441172719",
  paymentAmount: 30,
  bookCopyId: 10,
  transactionMode: "buy",
  bookType: "PHYSICAL",
  returnTime: null,
};
const request = {
  id: 1,
  orderId: 5,
  bookCopyId: 10,
  state: "OPEN",
  approvedAmount: null,
};
const action = (item = book, tickets = [], order = 5, status = "PAID") =>
  purchaseTicketAction(order, status, item, tickets);

test("physical purchased books offer Refund and borrowed books offer Return", () => {
  assert.equal(action().kind, "REFUND");
  assert.equal(action({ ...book, transactionMode: "borrow" }).kind, "RETURN");
});
test("eBooks and audiobooks never offer a financial ticket even if supplied a physical copy ID", () => {
  for (const bookType of ["EBOOK", "AUDIOBOOK"])
    assert.equal(action({ ...book, bookType }), null);
  assert.equal(action({ ...book, bookCopyId: null }), null);
});
test("returned borrowed books never gain a separate refund action", () => {
  assert.equal(
    action({ ...book, transactionMode: "borrow", returnTime: "2026-10-26" })
      .kind,
    "RETURNED",
  );
});
test("Open tickets are viewed and Draft tickets are resumed instead of duplicated", () => {
  assert.equal(action(book, [request]).kind, "VIEW");
  assert.equal(action(book, [{ ...request, state: "DRAFT" }]).kind, "DRAFT");
});
test("requests match exact copy and order, not ISBN or another borrowing of the same copy", () => {
  assert.equal(action(book, [{ ...request, bookCopyId: 11 }]).kind, "REFUND");
  assert.equal(action(book, [request], 6).kind, "REFUND");
});
test("rejected and cancelled requests allow a new eligible ticket", () => {
  for (const resolution of ["REJECTED", "CANCELLED"])
    assert.equal(
      action(book, [{ ...request, state: "CLOSED", resolution }]).kind,
      "REFUND",
    );
});
test("pending approved refunds reduce the remaining amount using integer cents", () => {
  const pending = {
    ...request,
    state: "CLOSED",
    approvedAmount: 12.34,
    refundStatus: "PENDING",
  };
  assert.equal(action(book, [pending]).maxRefund, 17.66);
  assert.equal(
    action({ ...book, paymentAmount: 0.3 }, [
      { ...pending, approvedAmount: 0.1 },
    ]).maxRefund,
    0.2,
  );
});
test("a fully allocated refund links to its status without inviting another refund", () => {
  const result = action(book, [
    {
      ...request,
      state: "CLOSED",
      approvedAmount: 30,
      refundStatus: "REQUESTED",
    },
  ]);
  assert.equal(result.kind, "VIEW");
  assert.equal(result.label, "View refund");
  assert.equal(result.maxRefund, 0);
});
test("unpaid and cancelled orders have no return or refund actions", () => {
  for (const status of ["PENDING", "CANCELLED"])
    assert.equal(action(book, [], 5, status), null);
  assert.equal(action(book, [], 5, "COMPLETED").kind, "REFUND");
});
