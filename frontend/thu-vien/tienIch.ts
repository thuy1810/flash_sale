import { clsx, type ClassValue } from 'clsx';
import { twMerge } from 'tailwind-merge';

/** Gộp các lớp CSS Tailwind an toàn, tránh xung đột lớp. */
export function gopLopCss(...cacLop: ClassValue[]) {
    return twMerge(clsx(cacLop));
}

/** Định dạng số tiền sang đơn vị tiền tệ Việt Nam (VND). */
export function dinhDangTienTe(soTien: number): string {
    return new Intl.NumberFormat('vi-VN', {
        style: 'currency',
        currency: 'VND',
    }).format(soTien);
}

/** Định dạng chuỗi thời gian ISO sang ngày giờ Việt Nam (Asia/Ho_Chi_Minh). */
export function dinhDangNgayGio(chuoiNgay: string): string {
    const ngay = new Date(chuoiNgay);
    return new Intl.DateTimeFormat('vi-VN', {
        timeZone: 'Asia/Ho_Chi_Minh',
        day: '2-digit',
        month: '2-digit',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        second: '2-digit',
    }).format(ngay);
}

/** Tính chuỗi thời gian còn lại (phút/giây) tính đến mốc hạn chót. */
export function dinhDangThoiGianConLai(hanChot: string): string {
    const hienTai = new Date();
    const ketThuc = new Date(hanChot);
    const chenhLech = ketThuc.getTime() - hienTai.getTime();

    if (chenhLech <= 0) return 'Hết hạn';

    const phut = Math.floor(chenhLech / 60000);
    const giay = Math.floor((chenhLech % 60000) / 1000);

    if (phut > 0) {
        return `${phut}p ${giay}s`;
    }
    return `${giay}s`;
}

/** Kiểm tra mốc hạn chót đã quá hạn hay chưa. */
export function daHetHan(hanChot: string): boolean {
    return new Date(hanChot).getTime() < Date.now();
}
