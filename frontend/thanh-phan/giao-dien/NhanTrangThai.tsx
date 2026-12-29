import * as React from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';

import { gopLopCss } from '@/thu-vien/tienIch';

/** Định nghĩa các biến thể màu sắc cho nhãn trạng thái. */
const bienTheNhanTrangThai = cva(
    'inline-flex items-center justify-center rounded-full border px-2 py-0.5 text-xs font-medium w-fit whitespace-nowrap shrink-0 [&>svg]:size-3 gap-1 [&>svg]:pointer-events-none focus-visible:border-ring focus-visible:ring-ring/50 focus-visible:ring-[3px] aria-invalid:ring-destructive/20 dark:aria-invalid:ring-destructive/40 aria-invalid:border-destructive transition-[color,box-shadow] overflow-hidden',
    {
        variants: {
            bienThe: {
                macDinh:
                    'border-transparent bg-primary text-primary-foreground [a&]:hover:bg-primary/90',
                phu: 'border-transparent bg-secondary text-secondary-foreground [a&]:hover:bg-secondary/90',
                huyBo:
                    'border-transparent bg-destructive text-white [a&]:hover:bg-destructive/90 focus-visible:ring-destructive/20 dark:focus-visible:ring-destructive/40 dark:bg-destructive/60',
                vien: 'text-foreground [a&]:hover:bg-accent [a&]:hover:text-accent-foreground',
                // Các biến thể tùy chỉnh cho trạng thái nghiệp vụ
                thanhCong:
                    'border-transparent bg-green-500 text-white [a&]:hover:bg-green-600',
                canhBao:
                    'border-transparent bg-yellow-500 text-white [a&]:hover:bg-yellow-600',
                nguyHiem:
                    'border-transparent bg-red-500 text-white [a&]:hover:bg-red-600',
                thongTin:
                    'border-transparent bg-blue-500 text-white [a&]:hover:bg-blue-600',
            },
        },
        defaultVariants: {
            bienThe: 'macDinh',
        },
    }
);

export type ThuocTinhNhanTrangThai = React.ComponentProps<'span'> &
    VariantProps<typeof bienTheNhanTrangThai> & {
        dungPhanTuCon?: boolean;
    };

/** Thành phần nhãn nhỏ hiển thị trạng thái đơn hàng, chiến dịch hoặc vai trò. */
function NhanTrangThai({
    className,
    bienThe,
    dungPhanTuCon = false,
    ...thuocTinhKhac
}: ThuocTinhNhanTrangThai) {
    const ThePhanTu = dungPhanTuCon ? Slot : 'span';

    return (
        <ThePhanTu
            data-slot="badge"
            className={gopLopCss(bienTheNhanTrangThai({ bienThe }), className)}
            {...thuocTinhKhac}
        />
    );
}

export { NhanTrangThai, bienTheNhanTrangThai };
