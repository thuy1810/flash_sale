import * as React from 'react';
import { gopLopCss } from '@/thu-vien/tienIch';

/** Khung giữ chỗ nhấp nháy hiển thị trong lúc chờ tải nội dung. */
function KhungChoTai({
    className,
    ...thuocTinhKhac
}: React.ComponentProps<'div'>) {
    return (
        <div
            data-slot="skeleton"
            className={gopLopCss('bg-accent animate-pulse rounded-md', className)}
            {...thuocTinhKhac}
        />
    );
}

export { KhungChoTai };
