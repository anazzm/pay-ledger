export default function Pager({ data, onPage }) {
  if (!data || data.totalPages < 2) return null;
  return (
    <nav className="pager" aria-label="Pages">
      <button type="button" className="secondary" disabled={data.page === 0} onClick={() => onPage(data.page - 1)}>
        Newer
      </button>
      <span>Page {data.page + 1} of {data.totalPages}</span>
      <button type="button" className="secondary" disabled={data.page + 1 >= data.totalPages}
        onClick={() => onPage(data.page + 1)}>
        Older
      </button>
    </nav>
  );
}
