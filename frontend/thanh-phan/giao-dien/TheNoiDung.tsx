import * as React from 'react';

import { gopLopCss } from '@/thu-vien/tienIch';

/** Khung thẻ nội dung chính có viền bo góc và đổ bóng nhẹ. */
function TheNoiDung({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card"
            className={gopLopCss(
                'bg-card text-card-foreground flex flex-col gap-6 rounded-xl border py-6 shadow-sm',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

/** Phần đầu của thẻ nội dung, chứa tiêu đề, mô tả và hành động góc phải. */
function DauTheNoiDung({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-header"
            className={gopLopCss(
                '@container/card-header grid auto-rows-min grid-rows-[auto_auto] items-start gap-2 px-6 has-data-[slot=card-action]:grid-cols-[1fr_auto] [.border-b]:pb-6',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

/** Tiêu đề hiển thị trong phần đầu thẻ nội dung. */
function TieuDeThe({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-title"
            className={gopLopCss('leading-none font-semibold', className)}
            {...thuocTinhKhac}
        />
    );
}

/** Dòng mô tả phụ nằm dưới tiêu đề thẻ. */
function MoTaThe({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-description"
            className={gopLopCss('text-muted-foreground text-sm', className)}
            {...thuocTinhKhac}
        />
    );
}

/** Vùng đặt nút hoặc liên kết hành động ở góc trên bên phải thẻ. */
function HanhDongThe({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-action"
            className={gopLopCss(
                'col-start-2 row-span-2 row-start-1 self-start justify-self-end',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

/** Phần thân chính chứa nội dung của thẻ. */
function ThanTheNoiDung({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-content"
            className={gopLopCss('px-6', className)}
            {...thuocTinhKhac}
        />
    );
}

/** Phần chân thẻ, thường dùng để đặt các nút xác nhận hoặc thông tin tóm tắt. */
function ChanTheNoiDung({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="card-footer"
            className={gopLopCss('flex items-center px-6 [.border-t]:pt-6', className)}
            {...thuocTinhKhac}
        />
    );
}

export {
    TheNoiDung,
    DauTheNoiDung,
    ChanTheNoiDung,
    TieuDeThe,
    HanhDongThe,
    MoTaThe,
    ThanTheNoiDung,
};
