import { useState } from "react";
import api from "../services/api";
import { Link, useNavigate } from "react-router-dom";
import { getRoleFromToken, isLoggedIn } from "../utils/jwt";
import { getErrorMessage } from "../utils/errors";

function ProductCard({ product, onDelete }) {

    const navigate = useNavigate();
    const [adding, setAdding] = useState(false);

    const role = getRoleFromToken();
    const stock = product.stock ?? 0;
    const outOfStock = stock <= 0;

    const addToCart = async () => {

        if (!isLoggedIn()) {
            alert("Please login first");
            navigate("/login");
            return;
        }

        setAdding(true);

        try {
            await api.post("/cart", { productId: product.id, quantity: 1 });
            alert("Added To Cart");
        } catch (error) {
            alert(getErrorMessage(error, "Failed To Add Product"));
        } finally {
            setAdding(false);
        }
    };

    const handleDelete = () => {
        if (window.confirm("Are you sure you want to delete this product?")) {
            onDelete(product.id);
        }
    };

    return (
        <div className="card border-0 shadow-lg h-100">

            <img
                src={product.imageUrl || "https://via.placeholder.com/300"}
                className="card-img-top"
                alt={product.name}
                style={{ height: "220px", objectFit: "cover" }}
            />

            <div className="card-body">
                <h4 className="fw-bold">{product.name}</h4>

                <p className="text-muted">{product.description}</p>

                <h3 className="text-success">₹{product.price}</h3>

                {outOfStock ? (
                    <span className="badge bg-secondary">Out of stock</span>
                ) : stock <= 5 ? (
                    <span className="badge bg-warning text-dark">Only {stock} left</span>
                ) : (
                    <span className="badge bg-success">In stock</span>
                )}
            </div>

            <div className="card-footer bg-white border-0">

                <button
                    className="btn btn-primary w-100"
                    onClick={addToCart}
                    disabled={outOfStock || adding}
                >
                    {outOfStock ? "Out of stock" : adding ? "Adding..." : "Add To Cart"}
                </button>

                {role === "ADMIN" && (
                    <>
                        <Link
                            to={`/admin/edit-product/${product.id}`}
                            className="btn btn-warning w-100 mt-2"
                        >
                            Edit Product
                        </Link>

                        {onDelete && (
                            <button
                                className="btn btn-danger w-100 mt-2"
                                onClick={handleDelete}
                            >
                                Delete Product
                            </button>
                        )}
                    </>
                )}

            </div>
        </div>
    );
}

export default ProductCard;
