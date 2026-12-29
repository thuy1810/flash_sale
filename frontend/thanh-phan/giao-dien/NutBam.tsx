import * as React from 'react';
import { Slot } from '@radix-ui/react-slot';
import { cva, type VariantProps } from 'class-variance-authority';
import { Loader2Icon } from 'lucide-react';

import { gopLopCss } from '@/thu-vien/tienIch';

/** Định nghĩa các biến thể kiểu dáng và kích thước cho nút bấm. */
const bienTheNutBam = cva(
    "inline-flex items-center justify-center gap-2 whitespace-nowrap rounded-md text-sm font-medium transition-all disabled:pointer-events-none disabled:opacity-50 [&_svg]:pointer-events-none [&_svg:not([class*='size-'])]:size-4 shrink-0 [&_svg]:shrink-0 outline-none focus-visible:border-ring focus-visible:ring-ring/50 focus-visible:ring-[3px] aria-invalid:ring-destructive/20 dark:aria-invalid:ring-destructive/40 aria-invalid:border-destructive",
    {
        variants: {
            bienThe: {
                macDinh: 'bg-primary text-primary-foreground hover:bg-primary/90',
                huyBo:
                    'bg-destructive text-white hover:bg-destructive/90 focus-visible:ring-destructive/20 dark:focus-visible:ring-destructive/40 dark:bg-destructive/60',
                vien:
                    'border bg-background shadow-xs hover:bg-accent hover:text-accent-foreground dark:bg-input/30 dark:border-input dark:hover:bg-input/50',
                phu: 'bg-secondary text-secondary-foreground hover:bg-secondary/80',
                trongSuot:
                    'hover:bg-accent hover:text-accent-foreground dark:hover:bg-accent/50',
                lienKet: 'text-primary underline-offset-4 hover:underline',
            },
            kichThuoc: {
                macDinh: 'h-9 px-4 py-2 has-[>svg]:px-3',
                nho: 'h-8 rounded-md gap-1.5 px-3 has-[>svg]:px-2.5',
                lon: 'h-10 rounded-md px-6 has-[>svg]:px-4',
                bieuTuong: 'size-9',
                bieuTuongNho: 'size-8',
                bieuTuongLon: 'size-10',
            },
        },
        defaultVariants: {
            bienThe: 'macDinh',
            kichThuoc: 'macDinh',
        },
    }
);

export type ThuocTinhNutBam = React.ComponentProps<'button'> &
    VariantProps<typeof bienTheNutBam> & {
        dungPhanTuCon?: boolean;
        dangTai?: boolean;
    };

/** Thành phần nút bấm chuẩn hỗ trợ trạng thái đang tải và nhiều biến thể hiển thị. */
function NutBam({
    className,
    bienThe = 'macDinh',
    kichThuoc = 'macDinh',
    dungPhanTuCon = false,
    dangTai = false,
    children,
    disabled,
    ...thuocTinhKhac
}: ThuocTinhNutBam) {
    const ThePhanTu = dungPhanTuCon ? Slot : 'button';

    return (
        <ThePhanTu
            data-slot="button"
            data-variant={bienThe}
            data-size={kichThuoc}
            className={gopLopCss(bienTheNutBam({ bienThe, kichThuoc, className }))}
            disabled={disabled || dangTai}
            {...thuocTinhKhac}
        >
            {dangTai && <Loader2Icon className="size-4 animate-spin" />}
            {children}
        </ThePhanTu>
    );
}

export { NutBam, bienTheNutBam };
