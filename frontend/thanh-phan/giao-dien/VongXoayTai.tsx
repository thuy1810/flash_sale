import * as React from 'react';
import { Loader2Icon } from 'lucide-react';

import { gopLopCss } from '@/thu-vien/tienIch';

/** Biểu tượng vòng xoay biểu thị trạng thái đang tải dữ liệu. */
function VongXoayTai({
    className,
    ...thuocTinhKhac
}: React.ComponentProps<'svg'>) {
    return (
        <Loader2Icon
            role="status"
            aria-label="Đang tải"
            className={gopLopCss('size-4 animate-spin', className)}
            {...thuocTinhKhac}
        />
    );
}

export { VongXoayTai };
