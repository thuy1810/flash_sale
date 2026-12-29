'use client';

import * as React from 'react';
import * as HopThoaiGoc from '@radix-ui/react-dialog';
import { XIcon } from 'lucide-react';

import { gopLopCss } from '@/thu-vien/tienIch';

/** Thành phần gốc điều khiển trạng thái đóng/mở của hộp thoại. */
function HopThoai({
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Root>) {
    return <HopThoaiGoc.Root data-slot="dialog" {...thuocTinhKhac} />;
}

/** Nút kích hoạt mở hộp thoại. */
function NutMoHopThoai({
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Trigger>) {
    return <HopThoaiGoc.Trigger data-slot="dialog-trigger" {...thuocTinhKhac} />;
}

/** Cổng kết xuất hộp thoại ra ngoài cây DOM hiện tại. */
function CongHopThoai({
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Portal>) {
    return <HopThoaiGoc.Portal data-slot="dialog-portal" {...thuocTinhKhac} />;
}

/** Nút đóng hộp thoại. */
function NutDongHopThoai({
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Close>) {
    return <HopThoaiGoc.Close data-slot="dialog-close" {...thuocTinhKhac} />;
}

/** Lớp nền mờ phủ phía sau hộp thoại. */
function LopPhuHopThoai({
    className,
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Overlay>) {
    return (
        <HopThoaiGoc.Overlay
            data-slot="dialog-overlay"
            className={gopLopCss(
                'data-[state=open]:animate-in data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=open]:fade-in-0 fixed inset-0 z-50 bg-black/50',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

export type ThuocTinhNoiDungHopThoai = React.ComponentProps<
    typeof HopThoaiGoc.Content
> & {
    hienNutDong?: boolean;
};

/** Khung nội dung trung tâm của hộp thoại, kèm nút đóng góc trên bên phải. */
function NoiDungHopThoai({
    className,
    children,
    hienNutDong = true,
    ...thuocTinhKhac
}: ThuocTinhNoiDungHopThoai) {
    return (
        <CongHopThoai data-slot="dialog-portal">
            <LopPhuHopThoai />
            <HopThoaiGoc.Content
                data-slot="dialog-content"
                className={gopLopCss(
                    'bg-background data-[state=open]:animate-in data-[state=closed]:animate-out data-[state=closed]:fade-out-0 data-[state=open]:fade-in-0 data-[state=closed]:zoom-out-95 data-[state=open]:zoom-in-95 fixed top-[50%] left-[50%] z-50 grid w-full max-w-[calc(100%-2rem)] translate-x-[-50%] translate-y-[-50%] gap-4 rounded-lg border p-6 shadow-lg duration-200 outline-none sm:max-w-lg',
                    className
                )}
                {...thuocTinhKhac}
            >
                {children}
                {hienNutDong && (
                    <HopThoaiGoc.Close
                        data-slot="dialog-close"
                        className="ring-offset-background focus:ring-ring data-[state=open]:bg-accent data-[state=open]:text-muted-foreground absolute top-4 right-4 rounded-xs opacity-70 transition-opacity hover:opacity-100 focus:ring-2 focus:ring-offset-2 focus:outline-hidden disabled:pointer-events-none [&_svg]:pointer-events-none [&_svg]:shrink-0 [&_svg:not([class*='size-'])]:size-4"
                    >
                        <XIcon />
                        <span className="sr-only">Đóng</span>
                    </HopThoaiGoc.Close>
                )}
            </HopThoaiGoc.Content>
        </CongHopThoai>
    );
}

/** Phần đầu hộp thoại chứa tiêu đề và mô tả. */
function DauHopThoai({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="dialog-header"
            className={gopLopCss(
                'flex flex-col gap-2 text-center sm:text-left',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

/** Phần chân hộp thoại chứa các nút thao tác. */
function ChanHopThoai({ className, ...thuocTinhKhac }: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="dialog-footer"
            className={gopLopCss(
                'flex flex-col-reverse gap-2 sm:flex-row sm:justify-end',
                className
            )}
            {...thuocTinhKhac}
        />
    );
}

/** Tiêu đề chính của hộp thoại. */
function TieuDeHopThoai({
    className,
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Title>) {
    return (
        <HopThoaiGoc.Title
            data-slot="dialog-title"
            className={gopLopCss('text-lg leading-none font-semibold', className)}
            {...thuocTinhKhac}
        />
    );
}

/** Mô tả chi tiết trong hộp thoại. */
function MoTaHopThoai({
    className,
    ...thuocTinhKhac
}: React.ComponentProps<typeof HopThoaiGoc.Description>) {
    return (
        <HopThoaiGoc.Description
            data-slot="dialog-description"
            className={gopLopCss('text-muted-foreground text-sm', className)}
            {...thuocTinhKhac}
        />
    );
}

export {
    HopThoai,
    NutDongHopThoai,
    NoiDungHopThoai,
    MoTaHopThoai,
    ChanHopThoai,
    DauHopThoai,
    LopPhuHopThoai,
    CongHopThoai,
    TieuDeHopThoai,
    NutMoHopThoai,
};
