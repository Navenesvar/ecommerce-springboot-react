import { useEffect, useState } from "react";
import api from "../services/api";
import Navbar from "../components/Navbar";
import ProductCard from "../components/ProductCard";
import Pagination from "../components/Pagination";
import { getErrorMessage } from "../utils/errors";

const PAGE_SIZE = 9;

function Products() {

    const [data, setData] = useState({ content: [], page: 0, totalPages: 0 });
    const [page, setPage] = useState(0);
    const [search, setSearch] = useState("");
    const [query, setQuery] = useState("");
    const [error, setError] = useState("");

    // Wait until the user stops typing before searching the server.
    useEffect(() => {
        const timer = setTimeout(() => {
            setQuery(search.trim());
            setPage(0);
        }, 350);
        return () => clearTimeout(timer);
    }, [search]);

    useEffect(() => {
        let cancelled = false;

        api.get("/products", { params: { q: query || undefined, page, size: PAGE_SIZE } })
            .then((response) => {
                if (!cancelled) {
                    setData(response.data);
                    setError("");
                }
            })
            .catch((err) => {
                if (!cancelled) setError(getErrorMessage(err, "Could not load products"));
            });

        return () => { cancelled = true; };
    }, [query, page]);

    const deleteProduct = async (id) => {
        try {
            await api.delete(`/products/${id}`);
            setData((d) => ({ ...d, content: d.content.filter((p) => p.id !== id) }));
        } catch (err) {
            alert(getErrorMessage(err, "Could not delete product"));
        }
    };

    return (
        <>
            <Navbar />

            <div className="container mt-5">

                <h1 className="text-center fw-bold mb-4">Featured Products</h1>

                <div className="row mb-4">
                    <div className="col-md-6 mx-auto">
                        <input
                            type="text"
                            className="form-control form-control-lg"
                            placeholder="Search products..."
                            value={search}
                            onChange={(e) => setSearch(e.target.value)}
                        />
                    </div>
                </div>

                {error && <div className="alert alert-danger">{error}</div>}

                {!error && data.content.length === 0 && (
                    <div className="alert alert-info text-center">No products found</div>
                )}

                <div className="row">
                    {data.content.map((product) => (
                        <div key={product.id} className="col-md-4 mb-4">
                            <ProductCard product={product} onDelete={deleteProduct} />
                        </div>
                    ))}
                </div>

                <Pagination
                    page={data.page}
                    totalPages={data.totalPages}
                    onChange={setPage}
                />

            </div>
        </>
    );
}

export default Products;
