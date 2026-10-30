import { ExternalLink, ShoppingBag } from "lucide-react";
import { Link } from "react-router-dom";
import type { OrderSummary } from "../../api/chat";

export interface ChatOrderCardProps {
  order: OrderSummary;
  onSelect?: (orderId: number) => void;
  onNavigate?: () => void;
  disabled?: boolean;
}

const currencyFormatter = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

function getStatusBadgeClass(status: string) {
  switch (status.toUpperCase()) {
    case "PAID":
    case "SUCCEEDED":
    case "COMPLETED":
      return "border-emerald-200 bg-emerald-50 text-emerald-800";
    case "PENDING":
    case "OPEN":
    case "CREATING":
    case "PROCESSING":
      return "border-amber-200 bg-amber-50 text-amber-800";
    case "CANCELLED":
    case "EXPIRED":
      return "border-red-200 bg-red-50 text-red-800";
    case "REFUND_PENDING":
    case "REFUNDED":
    case "REVIEW":
      return "border-blue-200 bg-blue-50 text-blue-800";
    default:
      return "border-openbook-line bg-paper-100 text-openbook-900";
  }
}

/**
 * Compact, clickable order card rendered in chat for list_user_orders / display_order_cards.
 * Clicking the card sends "Order #<orderId>" on behalf of the user.
 */
export function ChatOrderCard({
  order,
  onSelect,
  onNavigate,
  disabled = false,
}: ChatOrderCardProps) {
  const formattedDate = new Date(order.createdAt).toLocaleDateString(undefined, {
    year: "numeric",
    month: "short",
    day: "numeric",
  });

  return (
    <div
      role="button"
      tabIndex={disabled ? -1 : 0}
      onClick={() => {
        if (!disabled && onSelect) {
          onSelect(order.orderId);
        }
      }}
      onKeyDown={(e) => {
        if (!disabled && onSelect && (e.key === "Enter" || e.key === " ")) {
          e.preventDefault();
          onSelect(order.orderId);
        }
      }}
      className={`group relative flex min-w-0 max-w-full flex-col gap-2 overflow-hidden rounded-xl border border-openbook-line bg-white p-3 shadow-2xs transition-all ${
        disabled
          ? "cursor-not-allowed opacity-60"
          : "cursor-pointer hover:border-openbook-500 hover:shadow-xs active:scale-[0.99]"
      }`}
    >
      {/* Top Header: Order ID & Status */}
      <div className="flex items-center justify-between gap-2">
        <div className="flex items-center gap-1.5">
          <ShoppingBag className="h-3.5 w-3.5 text-openbook-600 shrink-0" />
          <span className="font-serif text-xs font-bold text-openbook-950 group-hover:text-openbook-700">
            Order #{order.orderId}
          </span>
        </div>

        <div className="flex items-center gap-2">
          <span
            className={`chip text-[10px] uppercase tracking-wider font-semibold border ${getStatusBadgeClass(
              order.orderStatus,
            )}`}
          >
            {order.orderStatus}
          </span>

          <Link
            to={`/order-detail?order_id=${order.orderId}`}
            onClick={(e) => {
              e.stopPropagation();
              onNavigate?.();
            }}
            title="View order details"
            className="text-openbook-400 hover:text-openbook-700 transition-colors p-0.5"
          >
            <ExternalLink className="h-3 w-3" />
          </Link>
        </div>
      </div>

      {/* Details Row: Date, Item count, Total */}
      <div className="flex flex-wrap items-center justify-between text-[11px] text-openbook-600 border-t border-openbook-line/60 pt-1.5">
        <div className="flex items-center gap-2">
          <span>{formattedDate}</span>
          <span>&bull;</span>
          <span>
            {order.itemCount} {order.itemCount === 1 ? "item" : "items"}
          </span>
        </div>
        <span className="font-semibold text-openbook-900 tabular-nums">
          {currencyFormatter.format(order.totalAmount)}
        </span>
      </div>
    </div>
  );
}

