import * as React from 'react';
import { ONhapLieu } from './ONhapLieu';
import { gopLopCss } from '@/thu-vien/tienIch';

export interface ThuocTinhONhapCoNhan extends React.ComponentProps<'input'> {
    nhan: string;
    loi?: string;
}

/** Ô nhập liệu đi kèm nhãn hiển thị phía trên và dòng thông báo lỗi phía dưới. */
function ONhapCoNhan({
    nhan,
    loi,
    className,
    id,
    ...thuocTinhKhac
}: ThuocTinhONhapCoNhan) {
    const maONhap = id || nhan.toLowerCase().replace(/\s+/g, '-');

    return (
        <div className="space-y-1">
            <label
                htmlFor={maONhap}
                className="block text-sm font-medium text-gray-700 dark:text-gray-300"
            >
                {nhan}
            </label>
            <ONhapLieu
                id={maONhap}
                className={gopLopCss(loi && 'border-red-500', className)}
                {...thuocTinhKhac}
            />
            {loi && <p className="text-sm text-red-500">{loi}</p>}
        </div>
    );
}

export { ONhapCoNhan };
