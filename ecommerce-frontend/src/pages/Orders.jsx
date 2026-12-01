import { useEffect, useState } from "react";
import api from "../services/api";
import Navbar from "../components/Navbar";
import Pagination from "../components/Pagination";
import { getErrorMessage } from "../utils/errors";

const STATUS_STYLE = {
    PLACED: "bg-primary",
    PAID: "bg-success",
    SHIPPED: "bg-info text-dark",
    DELIVERED: "bg-success",
    CANCELLED: "bg-secondary"
};

const PAGE_SIZE = 5;

function Orders() {

    const [data, setData] = useState({ content: [], page: 0, totalPages: 0 });
    const [page, setPage] = useState(0);
    const [loading, setLoading] = useState(true);
    const [message, setMessage] = useState("");

    useEffect(() => {
        let cancelled = false;

        api.get("/orders/my-orders", { params: { page, size: PAGE_SIZE } })
            .then((response) => { if (!cancelled) setData(response.data); })
            .catch((error) => { if (!cancelled) setMessage(getErrorMessage(error, "Could not load orders")); })
            .finally(() => { if (!cancelled) setLoading(false); });

        return () => { cancelled = true; };
    }, [page]);

    const cancelOrder = async (id) => {
        if (!window.confirm("Cancel this order?")) return;

        try {
            const response = await api.post(`/orders/${id}/cancel`);
            setData((d) => ({
                ...d,
                content: d.content.map((o) => (o.id === id ? response.data : o))
            }));
            setMessage("");
        } catch (error) {
            setMessage(getErrorMessage(error, "Could not cancel order"));
        }
    };

    return (
        <>
            <Navbar />

            <div className="container mt-5">

                <h1 className="mb-4">My Orders</h1>

                {message && <div className="alert alert-danger">{message}</div>}

                {loading ? (
                    <p>Loading...</p>
                ) : data.content.length === 0 ? (
                    <div className="alert alert-info">No Orders Found</div>
                ) : (
                    data.content.map((order) => (
                        <div key={order.id} className="card shadow-sm mb-3">
                            <div className="card-body">

                                <div className="d-flex justify-content-between align-items-start">
                                    <div>
                                        <h5 className="mb-1">Order #{order.id}</h5>
                                        <small className="text-muted">
                                            {order.createdAt
                                                ? new Date(order.createdAt).toLocaleString()
                                                : "Date not recorded"}
                                        </small>
                                    </div>

                                    <span className={`badge ${STATUS_STYLE[order.status] || "bg-dark"}`}>
                                        {order.status || "—"}
                                    </span>
                                </div>

                                <ul className="list-group list-group-flush my-3">
                                    {order.items.map((item, index) => (
                                        <li
                                            key={index}
                                            className="list-group-item d-flex justify-content-between px-0"
                                        >
                                            <span>
                                                {item.productName} × {item.quantity}
                                                <small className="text-muted"> (₹{item.unitPrice} each)</small>
                                            </span>
                                            <span>₹{item.lineTotal}</span>
                                        </li>
                                    ))}
                                </ul>

                                <div className="d-flex justify-content-between align-items-center">
                                    <div>
                                        <h5 className="mb-0">Total : ₹{order.totalAmount}</h5>
                                        <small className="text-muted">
                                            Payment: {order.paymentMethod || "—"} ({order.paymentStatus || "—"})
                                        </small>
                                        {order.shippingAddress && (
                                            <div>
                                                <small className="text-muted">
                                                    Ship to: {order.shippingAddress}
                                                </small>
                                            </div>
                                        )}
                                    </div>

                                    {(order.status === "PLACED" || order.status === "PAID") && (
                                        <button
                                            className="btn btn-outline-danger"
                                            onClick={() => cancelOrder(order.id)}
                                        >
                                            Cancel Order
                                        </button>
                                    )}
                                </div>

                            </div>
                        </div>
                    ))
                )}

                <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />

            </div>
        </>
    );
}

export default Orders;
