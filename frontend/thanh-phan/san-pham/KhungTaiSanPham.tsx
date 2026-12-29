import { KhungChoTai, TheNoiDung, ThanTheNoiDung } from '@/thanh-phan/giao-dien';

/** Khung giữ chỗ chờ tải cho một thẻ sản phẩm. */
export function KhungTaiSanPham() {
    return (
        <TheNoiDung className="overflow-hidden">
            {/* Khung chờ ảnh sản phẩm */}
            <KhungChoTai className="aspect-square w-full rounded-none" />

            <ThanTheNoiDung className="p-4">
                {/* Khung chờ tên sản phẩm */}
                <KhungChoTai className="h-5 w-3/4 mb-2" />

                {/* Khung chờ giá bán */}
                <KhungChoTai className="h-6 w-1/2 mb-3" />

                {/* Khung chờ nhãn tồn kho */}
                <div className="flex gap-2">
                    <KhungChoTai className="h-5 w-16 rounded-full" />
                    <KhungChoTai className="h-5 w-16 rounded-full" />
                    <KhungChoTai className="h-5 w-16 rounded-full" />
                </div>
            </ThanTheNoiDung>
        </TheNoiDung>
    );
}

export interface ThuocTinhLuoiKhungTaiSanPham {
    soLuong?: number;
}

/** Lưới nhiều khung chờ tải sản phẩm dùng khi tải danh sách gian hàng. */
export function LuoiKhungTaiSanPham({ soLuong = 8 }: ThuocTinhLuoiKhungTaiSanPham) {
    return (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-4 gap-6">
            {Array.from({ length: soLuong }).map((_, chiSo) => (
                <KhungTaiSanPham key={chiSo} />
            ))}
        </div>
    );
}
