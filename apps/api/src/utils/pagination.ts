export interface PageMeta {
  page: number;
  pageSize: number;
  total: number;
  totalPages: number;
}

export interface PagedItems<T> {
  items: T[];
  meta: PageMeta;
}

export const buildPageMeta = (page: number, pageSize: number, total: number): PageMeta => ({
  page,
  pageSize,
  total,
  totalPages: total === 0 ? 0 : Math.ceil(total / pageSize),
});

export const resolvePageSkip = (page: number, pageSize: number): number => (page - 1) * pageSize;
