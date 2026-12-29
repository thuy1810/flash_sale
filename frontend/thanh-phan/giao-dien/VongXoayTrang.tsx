import { VongXoayTai } from './VongXoayTai';

/** Màn hình vòng xoay căn giữa dùng khi đang tải toàn trang. */
export function VongXoayTrang() {
    return (
        <div className="flex items-center justify-center min-h-[400px]">
            <VongXoayTai className="size-8" />
        </div>
    );
}
