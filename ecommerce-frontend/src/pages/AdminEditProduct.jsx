import { useState, useEffect } from "react";
import { useParams, useNavigate } from "react-router-dom";
import api from "../services/api";
import Navbar from "../components/Navbar";
import { getErrorMessage } from "../utils/errors";

function AdminEditProduct() {

    const { id } = useParams();

    const navigate = useNavigate();

    const [product, setProduct] = useState({
        name: "",
        description: "",
        price: "",
        imageUrl: "",
        stock: 0
    });

    useEffect(() => {
        api.get(`/products/${id}`)
            .then((response) => setProduct(response.data))
            .catch((error) => alert(getErrorMessage(error, "Could not load product")));
    }, [id]);

    const handleChange = (e) => {

        setProduct({
            ...product,
            [e.target.name]: e.target.value
        });
    };

    const updateProduct = async (e) => {

        e.preventDefault();

        try {

            await api.put(`/products/${id}`, {
                name: product.name,
                description: product.description,
                imageUrl: product.imageUrl,
                price: Number(product.price),
                stock: Number(product.stock)
            });

            alert("Product Updated");

            navigate("/products");

        } catch (error) {

            alert(getErrorMessage(error, "Failed to update product"));
        }
    };

    return (
        <>
            <Navbar />

            <div className="container mt-5">

                <h2>Edit Product</h2>

                <form onSubmit={updateProduct}>

                    <input
                        type="text"
                        name="name"
                        className="form-control mb-3"
                        value={product.name}
                        onChange={handleChange}
                        placeholder="Product Name"
                    />

                    <input
                        type="text"
                        name="description"
                        className="form-control mb-3"
                        value={product.description ?? ""}
                        onChange={handleChange}
                        placeholder="Description"
                    />

                    <input
                        type="number"
                        name="price"
                        className="form-control mb-3"
                        value={product.price}
                        onChange={handleChange}
                        placeholder="Price"
                    />

                    <input
                        type="number"
                        name="stock"
                        min="0"
                        step="1"
                        className="form-control mb-3"
                        value={product.stock}
                        onChange={handleChange}
                        placeholder="Stock"
                    />

                    <input
                        type="text"
                        name="imageUrl"
                        className="form-control mb-3"
                        value={product.imageUrl ?? ""}
                        onChange={handleChange}
                        placeholder="Image URL"
                    />

                    <button
                        className="btn btn-success"
                    >
                        Update Product
                    </button>

                </form>

            </div>
        </>
    );
}

export default AdminEditProduct;