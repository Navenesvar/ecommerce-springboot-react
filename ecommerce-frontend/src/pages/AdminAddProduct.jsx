import { useState } from "react";
import api from "../services/api";
import Navbar from "../components/Navbar";
import { getErrorMessage } from "../utils/errors";

function AdminAddProduct() {

    const [formData, setFormData] = useState({
        name: "",
        description: "",
        price: "",
        imageUrl: "",
        stock: ""
    });

    const handleChange = (e) => {

        setFormData({
            ...formData,
            [e.target.name]: e.target.value
        });
    };

    const handleSubmit = async (e) => {

        e.preventDefault();

        try {

            await api.post("/products", {
                ...formData,
                price: Number(formData.price),
                stock: Number(formData.stock)
            });

            alert("Product Added Successfully");

            setFormData({
                name: "",
                description: "",
                price: "",
                imageUrl: "",
                stock: ""
            });

        } catch (error) {

            alert(getErrorMessage(error, "Failed to add product"));
        }
    };

    return (
        <>
            <Navbar />

            <div className="container mt-5">

                <h1>Add Product</h1>

                <form onSubmit={handleSubmit}>

                    <div className="mb-3">
                        <label>Name</label>

                        <input
                            type="text"
                            name="name"
                            className="form-control"
                            value={formData.name}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    <div className="mb-3">
                        <label>Description</label>

                        <textarea
                            name="description"
                            className="form-control"
                            value={formData.description}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    <div className="mb-3">
                        <label>Price</label>

                        <input
                            type="number"
                            name="price"
                            min="0.01"
                            step="0.01"
                            className="form-control"
                            value={formData.price}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    <div className="mb-3">
                        <label>Stock (units available)</label>

                        <input
                            type="number"
                            name="stock"
                            min="0"
                            step="1"
                            className="form-control"
                            value={formData.stock}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    <div className="mb-3">
                        <label>Image URL</label>

                        <input
                            type="text"
                            name="imageUrl"
                            className="form-control"
                            value={formData.imageUrl}
                            onChange={handleChange}
                            required
                        />
                    </div>

                    <button
                        type="submit"
                        className="btn btn-primary"
                    >
                        Add Product
                    </button>

                </form>

            </div>
        </>
    );
}

export default AdminAddProduct;