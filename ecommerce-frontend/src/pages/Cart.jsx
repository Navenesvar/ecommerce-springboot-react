import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import api from "../services/api";
import Navbar from "../components/Navbar";
import { getErrorMessage } from "../utils/errors";

function Cart() {

    const [cartItems, setCartItems] = useState([]);
    const [loading, setLoading] = useState(true);
    const [message, setMessage] = useState("");
    const [address, setAddress] = useState("");
    const [paymentMethod, setPaymentMethod] = useState("COD");
    const [placing, setPlacing] = useState(false);
    const navigate = useNavigate();

    useEffect(() => {
        api.get("/cart")
            .then((response) => setCartItems(response.data))
            .catch((error) => setMessage(getErrorMessage(error, "Could not load cart")))
            .finally(() => setLoading(false));
    }, []);

    const removeItem = async (id) => {
        try {
            await api.delete(`/cart/${id}`);
            setCartItems((items) => items.filter((item) => item.id !== id));
            setMessage("");
        } catch (error) {
            setMessage(getErrorMessage(error));
        }
    };

    // + / - are saved on the server; the screen shows what the server returns.
    const changeQty = async (item, delta) => {
        const quantity = item.quantity + delta;
        if (quantity < 1) return;

        try {
            const response = await api.put(`/cart/${item.id}`, { quantity });
            setCartItems((items) => items.map((i) => (i.id === item.id ? response.data : i)));
            setMessage("");
        } catch (error) {
            setMessage(getErrorMessage(error));
        }
    };

    const placeOrder = async (e) => {
        e.preventDefault();
        setPlacing(true);
        setMessage("");

        try {
            await api.post("/orders/place", {
                shippingAddress: address,
                paymentMethod
            });
            navigate("/orders");
        } catch (error) {
            setMessage(getErrorMessage(error, "Failed to place order"));
        } finally {
            setPlacing(false);
        }
    };

    const total = cartItems.reduce((sum, item) => sum + item.subtotal, 0);

    return (
        <>
            <Navbar />

            <div className="container mt-5">

                <h1 className="mb-4">Shopping Cart</h1>

                {message && <div className="alert alert-danger">{message}</div>}

                {loading ? (
                    <p>Loading...</p>
                ) : cartItems.length === 0 ? (
                    <div className="alert alert-info">Cart is empty</div>
                ) : (
                    <>
                        {cartItems.map((item) => (
                            <div key={item.id} className="card shadow-sm mb-3">
                                <div className="card-body">

                                    <h4>{item.product?.name || "Product"}</h4>

                                    <p>₹{item.product?.price || 0}</p>

                                    <div className="d-flex align-items-center gap-3">
                                        <button
                                            className="btn btn-danger"
                                            onClick={() => changeQty(item, -1)}
                                            disabled={item.quantity <= 1}
                                        >
                                            -
                                        </button>

                                        <h5 className="mb-0">{item.quantity}</h5>

                                        <button
                                            className="btn btn-success"
                                            onClick={() => changeQty(item, 1)}
                                            disabled={item.quantity >= (item.product?.stock ?? 0)}
                                        >
                                            +
                                        </button>

                                        <small className="text-muted">
                                            {item.product?.stock ?? 0} in stock
                                        </small>
                                    </div>

                                    <h5 className="mt-3">Subtotal : ₹{item.subtotal}</h5>

                                    <button
                                        className="btn btn-outline-danger mt-2"
                                        onClick={() => removeItem(item.id)}
                                    >
                                        Remove Item
                                    </button>

                                </div>
                            </div>
                        ))}

                        <form className="card shadow p-4 mb-5" onSubmit={placeOrder}>

                            <h3>Total : ₹{Math.round(total * 100) / 100}</h3>

                            <div className="mt-3">
                                <label className="form-label">Shipping address</label>
                                <textarea
                                    className="form-control"
                                    rows={3}
                                    value={address}
                                    onChange={(e) => setAddress(e.target.value)}
                                    maxLength={500}
                                    required
                                />
                            </div>

                            <div className="mt-3">
                                <label className="form-label">Payment method</label>
                                <select
                                    className="form-select"
                                    value={paymentMethod}
                                    onChange={(e) => setPaymentMethod(e.target.value)}
                                >
                                    <option value="COD">Cash on delivery</option>
                                    <option value="CARD">Card (simulated)</option>
                                    <option value="UPI">UPI (simulated)</option>
                                </select>
                                {paymentMethod !== "COD" && (
                                    <div className="form-text">
                                        Demo mode: no real payment is taken.
                                    </div>
                                )}
                            </div>

                            <button
                                type="submit"
                                className="btn btn-primary mt-4"
                                disabled={placing}
                            >
                                {placing ? "Placing order..." : "Place Order"}
                            </button>

                        </form>
                    </>
                )}

            </div>
        </>
    );
}

export default Cart;
