/** Simple Previous / Next pager for the server-side paginated lists (page is 0-based). */
function Pagination({ page, totalPages, onChange }) {

    if (totalPages <= 1) return null;

    return (
        <nav className="d-flex justify-content-center align-items-center gap-3 my-4">
            <button
                className="btn btn-outline-dark"
                disabled={page === 0}
                onClick={() => onChange(page - 1)}
            >
                Previous
            </button>

            <span>
                Page {page + 1} of {totalPages}
            </span>

            <button
                className="btn btn-outline-dark"
                disabled={page >= totalPages - 1}
                onClick={() => onChange(page + 1)}
            >
                Next
            </button>
        </nav>
    );
}

export default Pagination;
