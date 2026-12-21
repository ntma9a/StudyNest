package com.example.studynest.ui;

import android.app.DatePickerDialog;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.ScheduleItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Màn hình Thời khóa biểu:
 * - Chế độ xem chính: điều hướng theo tuần, chọn nhanh ngày bằng lịch, nhấn giữ thẻ để Sửa/Xóa.
 * - Chế độ thiết lập tuần mẫu: chọn khoảng thời gian học kỳ [Bắt đầu, Kết thúc],
 *   nhập môn học cho 7 ngày Thứ 2 - Chủ nhật và rải tự động vào SQLite.
 */
public class ThoiKhoaBieu extends Fragment {

    private static final int[] THU_TRONG_TUAN = {
            Calendar.MONDAY,
            Calendar.TUESDAY,
            Calendar.WEDNESDAY,
            Calendar.THURSDAY,
            Calendar.FRIDAY,
            Calendar.SATURDAY,
            Calendar.SUNDAY
    };

    private static final String[] NHAN_CAC_THU = {
            "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật"
    };

    private static final String[][] BANG_MAU_THE = {
            {"#BBDEFB", "#1E88E5"},
            {"#C8E6C9", "#43A047"},
            {"#FFCC80", "#FB8C00"},
            {"#F8BBD0", "#D81B60"},
            {"#E1BEE7", "#8E24AA"},
            {"#FFF59D", "#F9A825"}
    };

    private final SimpleDateFormat dinhDangNgayDb = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat dinhDangNgayNgan = new SimpleDateFormat("dd/MM", Locale.getDefault());
    private final SimpleDateFormat dinhDangNgayDayDu = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

    private StudyNestDbHelper coSoDuLieu;
    private String maNguoiDung = "guest";

    private TextView tvTieuDe;
    private ImageButton btnQuayLai;
    private ImageButton btnChonLichNhanh;
    private TextView tvKhoangThoiGianMau;
    private LinearLayout khungDieuHuongTuan;
    private TextView tvKhoangTuan;
    private LinearLayout khungDanhSachNgay;
    private FloatingActionButton nutThemThoiKhoaBieu;
    private MaterialButton nutHoanThien;

    private Calendar tuanHienTaiThuHai;
    private boolean dangThietLapMau = false;
    private Calendar ngayBatDauHocKy;
    private Calendar ngayKetThucHocKy;
    private final Map<Integer, List<MonHocTam>> dsMonMauTheoThu = new HashMap<>();
    private OnBackPressedCallback suKienNutBackHeThong;
    private final FirebaseCloudSync.SyncListener suKienDongBoCloud = () -> {
        if (isAdded() && coSoDuLieu != null && !dangThietLapMau) {
            capNhatGiaoDien();
        }
    };

    private static class MonHocTam {
        String tenMon;
        String gioBatDau;
        String gioKetThuc;
        String mauThe;

        MonHocTam(String tenMon, String gioBatDau, String gioKetThuc, String mauThe) {
            this.tenMon = tenMon;
            this.gioBatDau = gioBatDau;
            this.gioKetThuc = gioKetThuc;
            this.mauThe = mauThe;
        }
    }

    private interface SuKienLuuMonHoc {
        boolean khiLuu(String tenMon, String gioBatDau, String gioKetThuc, String mauThe);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.thoikhoabieu, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        coSoDuLieu = new StudyNestDbHelper(requireContext());
        FirebaseUser nguoiDung = FirebaseAuth.getInstance().getCurrentUser();
        maNguoiDung = nguoiDung != null ? nguoiDung.getUid() : "guest";
        tuanHienTaiThuHai = layThuHaiCuaTuan(Calendar.getInstance());

        anhXaGiaoDien(view);
        ganSuKien();
        capNhatGiaoDien();
    }

    @Override
    public void onStart() {
        super.onStart();
        FirebaseCloudSync.addListener(suKienDongBoCloud);
    }

    @Override
    public void onStop() {
        super.onStop();
        FirebaseCloudSync.removeListener(suKienDongBoCloud);
    }

    private void anhXaGiaoDien(@NonNull View goc) {
        btnQuayLai = goc.findViewById(R.id.btn_back);
        tvTieuDe = goc.findViewById(R.id.tv_title_schedule);
        btnChonLichNhanh = goc.findViewById(R.id.btn_calendar_view);
        tvKhoangThoiGianMau = goc.findViewById(R.id.tv_semester_range_banner);
        khungDieuHuongTuan = goc.findViewById(R.id.layout_week_nav);
        tvKhoangTuan = goc.findViewById(R.id.tv_week_range);
        khungDanhSachNgay = goc.findViewById(R.id.container_schedule_days);
        nutThemThoiKhoaBieu = goc.findViewById(R.id.fab_add_schedule);
        nutHoanThien = goc.findViewById(R.id.btn_finish_edit);

        ImageButton btnTuanTruoc = goc.findViewById(R.id.btn_prev_week);
        ImageButton btnTuanSau = goc.findViewById(R.id.btn_next_week);

        btnTuanTruoc.setOnClickListener(v -> chuyenTuan(-7));
        btnTuanSau.setOnClickListener(v -> chuyenTuan(7));
    }

    private void ganSuKien() {
        btnQuayLai.setOnClickListener(v -> xuLyQuayLai());
        btnChonLichNhanh.setOnClickListener(v -> moLichChonNhanhNgay());
        nutThemThoiKhoaBieu.setOnClickListener(v -> moHopThoaiChonThoiGian());
        nutHoanThien.setOnClickListener(v -> luuLichHocKyVaoDb());

        suKienNutBackHeThong = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                thoatCheDoThietLap();
            }
        };
        requireActivity().getOnBackPressedDispatcher()
                .addCallback(getViewLifecycleOwner(), suKienNutBackHeThong);
    }

    private void xuLyQuayLai() {
        if (dangThietLapMau) {
            thoatCheDoThietLap();
        } else if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openTab(MainActivity.TAB_HOME);
        }
    }

    private void thoatCheDoThietLap() {
        if (coMonTamNaoChua()) {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Hủy thiết lập?")
                    .setMessage("Các môn học tạm chưa lưu sẽ bị bỏ qua. Bạn có muốn quay lại?")
                    .setNegativeButton("Tiếp tục sửa", null)
                    .setPositiveButton("Quay lại", (hopThoai, nut) -> {
                        dangThietLapMau = false;
                        dsMonMauTheoThu.clear();
                        capNhatGiaoDien();
                    })
                    .show();
        } else {
            dangThietLapMau = false;
            capNhatGiaoDien();
        }
    }

    private void chuyenTuan(int soNgayLech) {
        tuanHienTaiThuHai.add(Calendar.DAY_OF_YEAR, soNgayLech);
        capNhatGiaoDien();
    }

    private void moLichChonNhanhNgay() {
        Calendar ngayMacDinh = (Calendar) tuanHienTaiThuHai.clone();
        DatePickerDialog hopLich = new DatePickerDialog(
                requireContext(),
                (boChon, nam, thang, ngay) -> {
                    Calendar ngayDuocChon = Calendar.getInstance();
                    ngayDuocChon.set(nam, thang, ngay, 0, 0, 0);
                    ngayDuocChon.set(Calendar.MILLISECOND, 0);
                    tuanHienTaiThuHai = layThuHaiCuaTuan(ngayDuocChon);
                    capNhatGiaoDien();
                },
                ngayMacDinh.get(Calendar.YEAR),
                ngayMacDinh.get(Calendar.MONTH),
                ngayMacDinh.get(Calendar.DAY_OF_MONTH)
        );
        hopLich.show();
    }

    private void capNhatGiaoDien() {
        if (suKienNutBackHeThong != null) {
            suKienNutBackHeThong.setEnabled(dangThietLapMau);
        }

        if (dangThietLapMau && ngayBatDauHocKy != null && ngayKetThucHocKy != null) {
            tvTieuDe.setText("Thiết lập tuần mẫu");
            btnChonLichNhanh.setVisibility(View.GONE);
            khungDieuHuongTuan.setVisibility(View.GONE);
            nutThemThoiKhoaBieu.setVisibility(View.GONE);
            tvKhoangThoiGianMau.setVisibility(View.VISIBLE);
            nutHoanThien.setVisibility(View.VISIBLE);
            tvKhoangThoiGianMau.setText(
                    "Áp dụng từ " + dinhDangNgayDayDu.format(ngayBatDauHocKy.getTime())
                            + " đến " + dinhDangNgayDayDu.format(ngayKetThucHocKy.getTime())
            );
            hienThiCheDoThietLap();
        } else {
            tvTieuDe.setText("Thời khóa biểu");
            btnChonLichNhanh.setVisibility(View.VISIBLE);
            khungDieuHuongTuan.setVisibility(View.VISIBLE);
            nutThemThoiKhoaBieu.setVisibility(View.VISIBLE);
            tvKhoangThoiGianMau.setVisibility(View.GONE);
            nutHoanThien.setVisibility(View.GONE);
            hienThiCheDoXemTuan();
        }
    }

    private void hienThiCheDoXemTuan() {
        Calendar chuNhatTuanNay = (Calendar) tuanHienTaiThuHai.clone();
        chuNhatTuanNay.add(Calendar.DAY_OF_YEAR, 6);

        int soTuan = tuanHienTaiThuHai.get(Calendar.WEEK_OF_YEAR);
        tvKhoangTuan.setText(
                "Tuần " + soTuan
                        + " (" + dinhDangNgayNgan.format(tuanHienTaiThuHai.getTime())
                        + " - " + dinhDangNgayNgan.format(chuNhatTuanNay.getTime()) + ")"
        );

        String ngayDauDb = dinhDangNgayDb.format(tuanHienTaiThuHai.getTime());
        String ngayCuoiDb = dinhDangNgayDb.format(chuNhatTuanNay.getTime());
        List<ScheduleItem> dsTrongTuan = coSoDuLieu.getSchedulesForDateRange(maNguoiDung, ngayDauDb, ngayCuoiDb);

        Map<String, List<ScheduleItem>> nhomTheoNgay = new HashMap<>();
        for (ScheduleItem buoiHoc : dsTrongTuan) {
            String khoaNgay = buoiHoc.getStudyDate() == null ? "" : buoiHoc.getStudyDate();
            List<ScheduleItem> dsNgay = nhomTheoNgay.get(khoaNgay);
            if (dsNgay == null) {
                dsNgay = new ArrayList<>();
                nhomTheoNgay.put(khoaNgay, dsNgay);
            }
            dsNgay.add(buoiHoc);
        }

        khungDanhSachNgay.removeAllViews();
        LayoutInflater boNap = LayoutInflater.from(requireContext());

        for (int i = 0; i < THU_TRONG_TUAN.length; i++) {
            Calendar ngayTrongTuan = (Calendar) tuanHienTaiThuHai.clone();
            ngayTrongTuan.add(Calendar.DAY_OF_YEAR, i);
            String khoaNgay = dinhDangNgayDb.format(ngayTrongTuan.getTime());

            View hangNgay = boNap.inflate(R.layout.item_thungay, khungDanhSachNgay, false);
            TextView tvTenThu = hangNgay.findViewById(R.id.tv_day_name);
            TextView tvNgayThang = hangNgay.findViewById(R.id.tv_day_date);
            LinearLayout khungCacMon = hangNgay.findViewById(R.id.ll_day_subjects);

            tvTenThu.setText(NHAN_CAC_THU[i]);
            tvNgayThang.setVisibility(View.VISIBLE);
            tvNgayThang.setText(dinhDangNgayNgan.format(ngayTrongTuan.getTime()));
            khungCacMon.removeAllViews();

            List<ScheduleItem> dsBuoiTrongNgay = nhomTheoNgay.get(khoaNgay);
            if (dsBuoiTrongNgay == null || dsBuoiTrongNgay.isEmpty()) {
                TextView tvTrong = new TextView(requireContext());
                tvTrong.setText("Không có lịch");
                tvTrong.setTextColor(requireContext().getColor(R.color.schedule_empty_text));
                tvTrong.setTextSize(13f);
                tvTrong.setGravity(Gravity.CENTER_VERTICAL);
                tvTrong.setPadding(doiDp(14), 0, doiDp(10), 0);
                tvTrong.setMinHeight(doiDp(58));
                tvTrong.setBackgroundResource(R.drawable.bg_schedule_empty);
                khungCacMon.addView(tvTrong, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        doiDp(58)
                ));
            } else {
                for (ScheduleItem buoiHoc : dsBuoiTrongNgay) {
                    String chuoiGio = buoiHoc.getStartTime() + " - " + buoiHoc.getEndTime();
                    if (buoiHoc.getRoom() != null && !buoiHoc.getRoom().trim().isEmpty()) {
                        chuoiGio += " • " + buoiHoc.getRoom().trim();
                    }
                    View theMon = taoTheMonHoc(
                            boNap,
                            khungCacMon,
                            buoiHoc.getSubjectName(),
                            chuoiGio,
                            buoiHoc.getCardColor(),
                            v -> {
                                moMenuBuoiHoc(buoiHoc);
                                return true;
                            }
                    );
                    khungCacMon.addView(theMon);
                }
            }
            khungDanhSachNgay.addView(hangNgay);
        }
    }

    private void hienThiCheDoThietLap() {
        khungDanhSachNgay.removeAllViews();
        LayoutInflater boNap = LayoutInflater.from(requireContext());

        for (int i = 0; i < THU_TRONG_TUAN.length; i++) {
            final int maThu = THU_TRONG_TUAN[i];
            View hangNgay = boNap.inflate(R.layout.item_thungay, khungDanhSachNgay, false);
            TextView tvTenThu = hangNgay.findViewById(R.id.tv_day_name);
            TextView tvNgayThang = hangNgay.findViewById(R.id.tv_day_date);
            LinearLayout khungCacMon = hangNgay.findViewById(R.id.ll_day_subjects);

            tvTenThu.setText(NHAN_CAC_THU[i]);
            tvNgayThang.setText("Tuần mẫu");
            tvNgayThang.setTextColor(requireContext().getColor(R.color.text_secondary));
            khungCacMon.removeAllViews();

            List<MonHocTam> dsTam = layDsTamTheoThu(maThu);
            Collections.sort(dsTam, Comparator.comparing(mon -> mon.gioBatDau));

            for (MonHocTam monTam : dsTam) {
                View theMon = taoTheMonHoc(
                        boNap,
                        khungCacMon,
                        monTam.tenMon,
                        monTam.gioBatDau + " - " + monTam.gioKetThuc,
                        monTam.mauThe,
                        v -> {
                            moMenuTheTam(maThu, monTam);
                            return true;
                        }
                );
                khungCacMon.addView(theMon);
            }

            MaterialButton nutThemMon = new MaterialButton(requireContext());
            nutThemMon.setText("+ Thêm môn");
            nutThemMon.setAllCaps(false);
            nutThemMon.setTextSize(13f);
            nutThemMon.setTextColor(requireContext().getColor(R.color.text_primary));
            nutThemMon.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.yellow_pastel_light)));
            nutThemMon.setCornerRadius(doiDp(12));
            LinearLayout.LayoutParams thongSoNut = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    doiDp(40)
            );
            thongSoNut.topMargin = doiDp(2);
            nutThemMon.setLayoutParams(thongSoNut);
            nutThemMon.setOnClickListener(v -> moHopThoaiNhapMon(
                    "Thêm môn - " + NHAN_CAC_THU[viTriThu(maThu)],
                    "Thêm",
                    "",
                    "",
                    "",
                    BANG_MAU_THE[0][0],
                    (tenMon, gioBatDau, gioKetThuc, mauThe) -> {
                        String thongBaoTrung = timMonTrungTrongThietLap(maThu, gioBatDau, gioKetThuc, null);
                        if (thongBaoTrung != null) {
                            Toast.makeText(requireContext(), thongBaoTrung, Toast.LENGTH_LONG).show();
                            return false;
                        }
                        layDsTamTheoThu(maThu).add(new MonHocTam(tenMon, gioBatDau, gioKetThuc, mauThe));
                        hienThiCheDoThietLap();
                        return true;
                    }
            ));
            khungCacMon.addView(nutThemMon);

            khungDanhSachNgay.addView(hangNgay);
        }
    }

    private View taoTheMonHoc(LayoutInflater boNap, ViewGroup khungCha,
                              String tenMon, String chuoiGio, String maMauNen,
                              View.OnLongClickListener suKienNhanGiu) {
        View theMon = boNap.inflate(R.layout.item_monhoc, khungCha, false);
        LinearLayout nenThe = theMon.findViewById(R.id.card_subject_root);
        View vienMauTrai = theMon.findViewById(R.id.view_subject_accent);
        TextView tvTenMon = theMon.findViewById(R.id.tv_subject_name);
        TextView tvGioHoc = theMon.findViewById(R.id.tv_subject_time);

        tvTenMon.setText(tenMon);
        tvGioHoc.setText(chuoiGio);

        String mauNenHopLe = chuanHoaMauNen(maMauNen);
        String mauVien = timMauVienTuongUng(mauNenHopLe);
        boolean darkMode = (getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        tvTenMon.setTextColor(requireContext().getColor(
                darkMode ? R.color.schedule_subject_text : R.color.text_primary));
        tvGioHoc.setTextColor(requireContext().getColor(
                darkMode ? R.color.schedule_subject_time : R.color.text_secondary));

        int mauNenThe;
        int mauVienThe;
        if (darkMode) {
            String[] mauNenSang = {"#BBDEFB", "#C8E6C9", "#FFCC80", "#F8BBD0", "#E1BEE7", "#FFF59D"};
            int[] nenToi = {
                    R.color.schedule_subject_blue, R.color.schedule_subject_green,
                    R.color.schedule_subject_orange, R.color.schedule_subject_pink,
                    R.color.schedule_subject_purple, R.color.schedule_subject_yellow
            };
            int[] vienToi = {
                    Color.parseColor("#83C8FF"), Color.parseColor("#8CE6A8"),
                    Color.parseColor("#FFC477"), Color.parseColor("#FF91BD"),
                    Color.parseColor("#C9A2FF"), Color.parseColor("#FFE477")
            };
            int mauIndex = 0;
            for (int i = 0; i < mauNenSang.length; i++) {
                if (mauNenSang[i].equalsIgnoreCase(mauNenHopLe)) {
                    mauIndex = i;
                    break;
                }
            }
            mauNenThe = requireContext().getColor(nenToi[mauIndex]);
            mauVienThe = vienToi[mauIndex];
        } else {
            mauNenThe = Color.parseColor(mauNenHopLe);
            mauVienThe = Color.parseColor(mauVien);
        }

        android.graphics.drawable.GradientDrawable subjectBg =
                new android.graphics.drawable.GradientDrawable();
        subjectBg.setColor(mauNenThe);
        subjectBg.setCornerRadius(getResources().getDisplayMetrics().density * 18f);
        subjectBg.setStroke(
                Math.max(1, Math.round(getResources().getDisplayMetrics().density)),
                Color.parseColor("#35FFFFFF")
        );
        nenThe.setBackground(subjectBg);
        nenThe.setClipToOutline(true);

        android.graphics.drawable.GradientDrawable accentBg =
                new android.graphics.drawable.GradientDrawable();
        accentBg.setColor(mauVienThe);
        accentBg.setCornerRadius(getResources().getDisplayMetrics().density * 4f);
        vienMauTrai.setBackground(accentBg);

        if (suKienNhanGiu != null) {
            nenThe.setOnLongClickListener(suKienNhanGiu);
        }
        return theMon;
    }

    /**
     * Bước 1: Chọn khoảng thời gian học kỳ [Ngày bắt đầu, Ngày kết thúc].
     */
    private void moHopThoaiChonThoiGian() {
        View giaoDienHopThoai = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_chon_thoigian, null);

        LinearLayout dongNgayBatDau = giaoDienHopThoai.findViewById(R.id.row_start_date);
        LinearLayout dongNgayKetThuc = giaoDienHopThoai.findViewById(R.id.row_end_date);
        TextView tvNgayBatDau = giaoDienHopThoai.findViewById(R.id.tv_start_date);
        TextView tvNgayKetThuc = giaoDienHopThoai.findViewById(R.id.tv_end_date);

        final Calendar lichBatDauChon = xoaGioTrongNgay(Calendar.getInstance());
        final Calendar lichKetThucChon = xoaGioTrongNgay(Calendar.getInstance());
        lichKetThucChon.add(Calendar.DAY_OF_YEAR, 83); // Mặc định 12 tuần

        tvNgayBatDau.setText(dinhDangNgayDayDu.format(lichBatDauChon.getTime()));
        tvNgayKetThuc.setText(dinhDangNgayDayDu.format(lichKetThucChon.getTime()));

        dongNgayBatDau.setOnClickListener(v -> {
            DatePickerDialog hopLich = new DatePickerDialog(
                    requireContext(),
                    (boChon, nam, thang, ngay) -> {
                        lichBatDauChon.set(nam, thang, ngay, 0, 0, 0);
                        lichBatDauChon.set(Calendar.MILLISECOND, 0);
                        tvNgayBatDau.setText(dinhDangNgayDayDu.format(lichBatDauChon.getTime()));
                    },
                    lichBatDauChon.get(Calendar.YEAR),
                    lichBatDauChon.get(Calendar.MONTH),
                    lichBatDauChon.get(Calendar.DAY_OF_MONTH)
            );
            hopLich.show();
        });

        dongNgayKetThuc.setOnClickListener(v -> {
            DatePickerDialog hopLich = new DatePickerDialog(
                    requireContext(),
                    (boChon, nam, thang, ngay) -> {
                        lichKetThucChon.set(nam, thang, ngay, 0, 0, 0);
                        lichKetThucChon.set(Calendar.MILLISECOND, 0);
                        tvNgayKetThuc.setText(dinhDangNgayDayDu.format(lichKetThucChon.getTime()));
                    },
                    lichKetThucChon.get(Calendar.YEAR),
                    lichKetThucChon.get(Calendar.MONTH),
                    lichKetThucChon.get(Calendar.DAY_OF_MONTH)
            );
            hopLich.getDatePicker().setMinDate(lichBatDauChon.getTimeInMillis());
            hopLich.show();
        });

        AlertDialog hopThoai = new AlertDialog.Builder(requireContext())
                .setView(giaoDienHopThoai)
                .create();

        Button nutHuy = giaoDienHopThoai.findViewById(R.id.btn_dialog_cancel);
        Button nutOk = giaoDienHopThoai.findViewById(R.id.btn_dialog_confirm);
        nutHuy.setOnClickListener(v -> hopThoai.dismiss());
        nutOk.setOnClickListener(v -> {
                if (lichKetThucChon.before(lichBatDauChon)) {
                    Toast.makeText(
                            requireContext(),
                            "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }
                ngayBatDauHocKy = (Calendar) lichBatDauChon.clone();
                ngayKetThucHocKy = (Calendar) lichKetThucChon.clone();
                dsMonMauTheoThu.clear();
                dangThietLapMau = true;
                hopThoai.dismiss();
                capNhatGiaoDien();
            });
        hopThoai.show();
        if (hopThoai.getWindow() != null) {
            hopThoai.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    /**
     * Bước 2 (thêm/sửa môn mẫu) & Bước 3 (sửa buổi học thực tế): Dialog thông tin môn học.
     */
    private void moHopThoaiNhapMon(String tieuDe, String nhanNutLuu,
                                   String tenBanDau, String gioBatDauBanDau,
                                   String gioKetThucBanDau, String mauBanDau,
                                   SuKienLuuMonHoc suKienLuu) {
        View giaoDienHopThoai = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_nhap_monhoc, null);

        EditText oNhapTenMon = giaoDienHopThoai.findViewById(R.id.et_subject_name);
        EditText oNhapGioBatDau = giaoDienHopThoai.findViewById(R.id.et_start_time);
        EditText oNhapGioKetThuc = giaoDienHopThoai.findViewById(R.id.et_end_time);
        LinearLayout khungBangMau = giaoDienHopThoai.findViewById(R.id.ll_color_palette);

        oNhapTenMon.setText(tenBanDau);
        if (!TextUtils.isEmpty(tenBanDau)) {
            oNhapTenMon.setSelection(tenBanDau.length());
        }
        oNhapGioBatDau.setText(gioBatDauBanDau == null ? "" : gioBatDauBanDau);
        oNhapGioKetThuc.setText(gioKetThucBanDau == null ? "" : gioKetThucBanDau);
        ganTuDongDinhDangGio(oNhapGioBatDau);
        ganTuDongDinhDangGio(oNhapGioKetThuc);

        final String[] mauDangChon = {chuanHoaMauNen(mauBanDau)};
        hienThiBangChonMau(khungBangMau, mauDangChon);

        AlertDialog hopThoai = new AlertDialog.Builder(requireContext())
                .setTitle(tieuDe)
                .setView(giaoDienHopThoai)
                .setNegativeButton("Hủy", null)
                .setPositiveButton(nhanNutLuu, null)
                .create();

        if (hopThoai.getWindow() != null && TextUtils.isEmpty(tenBanDau)) {
            hopThoai.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }

        hopThoai.setOnShowListener(d -> {
            Button nutLuu = hopThoai.getButton(AlertDialog.BUTTON_POSITIVE);
            nutLuu.setOnClickListener(v -> {
                String tenMon = oNhapTenMon.getText().toString().trim();
                if (tenMon.isEmpty()) {
                    oNhapTenMon.setError("Vui lòng nhập tên môn học");
                    oNhapTenMon.requestFocus();
                    return;
                }

                String chuoiGioBatDau = oNhapGioBatDau.getText().toString().trim();
                int[] gioPhutBatDau = tachGioPhutChuan(chuoiGioBatDau);
                if (gioPhutBatDau == null) {
                    oNhapGioBatDau.setError("Nhập giờ dạng 0800 hoặc 08:00");
                    oNhapGioBatDau.requestFocus();
                    return;
                }

                String chuoiGioKetThuc = oNhapGioKetThuc.getText().toString().trim();
                int[] gioPhutKetThuc = tachGioPhutChuan(chuoiGioKetThuc);
                if (gioPhutKetThuc == null) {
                    oNhapGioKetThuc.setError("Nhập giờ dạng 1800 hoặc 18:00");
                    oNhapGioKetThuc.requestFocus();
                    return;
                }

                int tongPhutBatDau = gioPhutBatDau[0] * 60 + gioPhutBatDau[1];
                int tongPhutKetThuc = gioPhutKetThuc[0] * 60 + gioPhutKetThuc[1];
                if (tongPhutKetThuc <= tongPhutBatDau) {
                    oNhapGioKetThuc.setError("Giờ kết thúc phải lớn hơn giờ bắt đầu");
                    oNhapGioKetThuc.requestFocus();
                    Toast.makeText(
                            requireContext(),
                            "Giờ kết thúc phải lớn hơn giờ bắt đầu",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }

                if (!suKienLuu.khiLuu(
                        tenMon,
                        dinhDangGioPhut(gioPhutBatDau[0], gioPhutBatDau[1]),
                        dinhDangGioPhut(gioPhutKetThuc[0], gioPhutKetThuc[1]),
                        mauDangChon[0]
                )) {
                    oNhapGioBatDau.setError("Lịch học bị trùng giờ");
                    oNhapGioBatDau.requestFocus();
                    return;
                }
                hopThoai.dismiss();
            });
        });
        hopThoai.show();
    }

    private void ganTuDongDinhDangGio(EditText oNhapGio) {
        oNhapGio.addTextChangedListener(new TextWatcher() {
            private boolean dangCapNhat = false;

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (dangCapNhat) {
                    return;
                }
                String chuoi = s.toString();
                if (!chuoi.contains(":") && chuoi.length() == 4) {
                    int[] gioPhut = tachGioPhutChuan(chuoi);
                    String ketQua = gioPhut != null
                            ? dinhDangGioPhut(gioPhut[0], gioPhut[1])
                            : (chuoi.substring(0, 2) + ":" + chuoi.substring(2, 4));
                    dangCapNhat = true;
                    s.replace(0, s.length(), ketQua);
                    dangCapNhat = false;
                }
            }
        });

        oNhapGio.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String chuoi = oNhapGio.getText().toString().trim();
                if (!chuoi.isEmpty() && !chuoi.contains(":")) {
                    int[] gioPhut = tachGioPhutChuan(chuoi);
                    if (gioPhut != null) {
                        oNhapGio.setText(dinhDangGioPhut(gioPhut[0], gioPhut[1]));
                    }
                }
            }
        });
    }

    private void hienThiBangChonMau(LinearLayout khungChua, String[] mauDangChon) {
        khungChua.removeAllViews();
        for (String[] capMau : BANG_MAU_THE) {
            final String mauNen = capMau[0];
            final String mauVien = capMau[1];

            TextView oMau = new TextView(requireContext());
            LinearLayout.LayoutParams thongSo = new LinearLayout.LayoutParams(doiDp(36), doiDp(36));
            thongSo.setMarginEnd(doiDp(10));
            oMau.setLayoutParams(thongSo);
            oMau.setGravity(Gravity.CENTER);
            oMau.setTextColor(Color.parseColor("#333333"));
            oMau.setTextSize(16f);

            veHinhTronMau(oMau, mauNen, mauVien, mauNen.equalsIgnoreCase(mauDangChon[0]));
            oMau.setOnClickListener(v -> {
                mauDangChon[0] = mauNen;
                hienThiBangChonMau(khungChua, mauDangChon);
            });
            khungChua.addView(oMau);
        }
    }

    private void veHinhTronMau(TextView oMau, String mauNen, String mauVien, boolean dangChon) {
        GradientDrawable hinhTron = new GradientDrawable();
        hinhTron.setShape(GradientDrawable.OVAL);
        hinhTron.setColor(Color.parseColor(mauNen));
        hinhTron.setStroke(dangChon ? doiDp(3) : doiDp(1), Color.parseColor(dangChon ? "#333333" : mauVien));
        oMau.setBackground(hinhTron);
        oMau.setText(dangChon ? "✓" : "");
    }

    /**
     * Bước 2 (Hoàn thiện): Tự động rải buổi học vào từng ngày hợp lệ trong [Bắt đầu, Kết thúc].
     */
    private void luuLichHocKyVaoDb() {
        if (!isAdded() || ngayBatDauHocKy == null || ngayKetThucHocKy == null) {
            return;
        }
        if (!coMonTamNaoChua()) {
            Toast.makeText(
                    requireContext(),
                    "Vui lòng thêm ít nhất 1 môn học cho tuần mẫu",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        List<ScheduleItem> dsBuoiHocTaoRa = new ArrayList<>();
        Calendar ngayDangXet = (Calendar) ngayBatDauHocKy.clone();
        while (!ngayDangXet.after(ngayKetThucHocKy)) {
            int maThu = ngayDangXet.get(Calendar.DAY_OF_WEEK);
            List<MonHocTam> dsTamTrongThu = dsMonMauTheoThu.get(maThu);
            if (dsTamTrongThu != null && !dsTamTrongThu.isEmpty()) {
                String chuoiNgayDb = dinhDangNgayDb.format(ngayDangXet.getTime());
                for (MonHocTam monTam : dsTamTrongThu) {
                    int soTiet = tinhSoTietHoc(monTam.gioBatDau, monTam.gioKetThuc);
                    dsBuoiHocTaoRa.add(new ScheduleItem(
                            0,
                            maNguoiDung,
                            monTam.tenMon,
                            maThu,
                            monTam.gioBatDau,
                            monTam.gioKetThuc,
                            soTiet,
                            "",
                            chuoiNgayDb,
                            monTam.mauThe
                    ));
                }
            }
            ngayDangXet.add(Calendar.DAY_OF_YEAR, 1);
        }

        if (dsBuoiHocTaoRa.isEmpty()) {
            Toast.makeText(
                    requireContext(),
                    "Không có buổi học nào khớp với khoảng thời gian đã chọn",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        coSoDuLieu.insertSchedulesBatch(maNguoiDung, dsBuoiHocTaoRa);
        tuanHienTaiThuHai = layThuHaiCuaTuan(ngayBatDauHocKy);
        dangThietLapMau = false;
        dsMonMauTheoThu.clear();
        capNhatGiaoDien();

        Toast.makeText(
                requireContext(),
                "Đã lưu " + dsBuoiHocTaoRa.size() + " buổi học vào thời khóa biểu",
                Toast.LENGTH_SHORT
        ).show();
    }

    private void moMenuTheTam(int maThu, MonHocTam monTam) {
        new AlertDialog.Builder(requireContext())
                .setTitle(monTam.tenMon)
                .setItems(new String[]{"Sửa", "Xóa"}, (hopThoai, luaChon) -> {
                    if (luaChon == 0) {
                        moHopThoaiNhapMon(
                                "Sửa môn học",
                                "Lưu",
                                monTam.tenMon,
                                monTam.gioBatDau,
                                monTam.gioKetThuc,
                                monTam.mauThe,
                                (tenMon, gioBatDau, gioKetThuc, mauThe) -> {
                                    String thongBaoTrung = timMonTrungTrongThietLap(maThu, gioBatDau, gioKetThuc, monTam);
                                    if (thongBaoTrung != null) {
                                        Toast.makeText(requireContext(), thongBaoTrung, Toast.LENGTH_LONG).show();
                                        return false;
                                    }
                                    monTam.tenMon = tenMon;
                                    monTam.gioBatDau = gioBatDau;
                                    monTam.gioKetThuc = gioKetThuc;
                                    monTam.mauThe = mauThe;
                                    hienThiCheDoThietLap();
                                    return true;
                                }
                        );
                    } else {
                        layDsTamTheoThu(maThu).remove(monTam);
                        hienThiCheDoThietLap();
                    }
                })
                .show();
    }

    /**
     * Bước 3: Nhấn giữ thẻ môn học trên màn hình xem chính để Sửa hoặc Xóa bản ghi SQLite.
     */
    private void moMenuBuoiHoc(ScheduleItem buoiHoc) {
        new AlertDialog.Builder(requireContext())
                .setTitle(buoiHoc.getSubjectName())
                .setItems(new String[]{"Sửa", "Xóa"}, (hopThoai, luaChon) -> {
                    if (luaChon == 0) {
                        moHopThoaiNhapMon(
                                "Sửa thông tin môn học",
                                "Lưu",
                                buoiHoc.getSubjectName(),
                                buoiHoc.getStartTime(),
                                buoiHoc.getEndTime(),
                                buoiHoc.getCardColor(),
                                (tenMon, gioBatDau, gioKetThuc, mauThe) -> {
                                    String thongBaoTrung = timMonTrungTrongNgayDb(
                                            buoiHoc.getStudyDate(),
                                            gioBatDau,
                                            gioKetThuc,
                                            buoiHoc.getId()
                                    );
                                    if (thongBaoTrung != null) {
                                        Toast.makeText(requireContext(), thongBaoTrung, Toast.LENGTH_LONG).show();
                                        return false;
                                    }
                                    int soTiet = tinhSoTietHoc(gioBatDau, gioKetThuc);
                                    coSoDuLieu.updateScheduleItem(
                                            buoiHoc.getId(),
                                            tenMon,
                                            gioBatDau,
                                            gioKetThuc,
                                            soTiet,
                                            mauThe
                                    );
                                    capNhatGiaoDien();
                                    return true;
                                }
                        );
                    } else {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Xác nhận xóa")
                                .setMessage("Bạn có chắc muốn xóa môn \"" + buoiHoc.getSubjectName() + "\" ở tất cả các tuần?")
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("OK", (hopXacNhan, nut) -> {
                                    int soDaXoa = coSoDuLieu.deleteScheduleSubjectAllWeeks(
                                            maNguoiDung,
                                            buoiHoc.getSubjectName()
                                    );
                                    capNhatGiaoDien();
                                    Toast.makeText(
                                            requireContext(),
                                            "Đã xóa " + soDaXoa + " buổi học của môn " + buoiHoc.getSubjectName(),
                                            Toast.LENGTH_SHORT
                                    ).show();
                                })
                                .show();
                    }
                })
                .show();
    }

    @Nullable
    private String timMonTrungTrongThietLap(int maThu, String gioBatDau, String gioKetThuc,
                                            @Nullable MonHocTam boQuaMonTam) {
        for (MonHocTam mon : layDsTamTheoThu(maThu)) {
            if (mon == boQuaMonTam) {
                continue;
            }
            if (coTrungGio(gioBatDau, gioKetThuc, mon.gioBatDau, mon.gioKetThuc)) {
                return "Lịch học bị trùng với môn \"" + mon.tenMon
                        + "\" (" + mon.gioBatDau + " - " + mon.gioKetThuc + ")";
            }
        }

        if (ngayBatDauHocKy != null && ngayKetThucHocKy != null) {
            String tuNgayDb = dinhDangNgayDb.format(ngayBatDauHocKy.getTime());
            String denNgayDb = dinhDangNgayDb.format(ngayKetThucHocKy.getTime());
            List<ScheduleItem> dsDaCo = coSoDuLieu.getSchedulesForDateRange(maNguoiDung, tuNgayDb, denNgayDb);
            for (ScheduleItem item : dsDaCo) {
                if (item.getDayOfWeek() == maThu
                        && coTrungGio(gioBatDau, gioKetThuc, item.getStartTime(), item.getEndTime())) {
                    return "Lịch học bị trùng với môn \"" + item.getSubjectName()
                            + "\" (" + item.getStartTime() + " - " + item.getEndTime() + ")";
                }
            }
        }
        return null;
    }

    @Nullable
    private String timMonTrungTrongNgayDb(@Nullable String ngayDb, String gioBatDau,
                                          String gioKetThuc, long boQuaId) {
        if (ngayDb == null || ngayDb.trim().isEmpty()) {
            return null;
        }
        List<ScheduleItem> dsTrongNgay = coSoDuLieu.getSchedulesForDateRange(maNguoiDung, ngayDb, ngayDb);
        for (ScheduleItem item : dsTrongNgay) {
            if (item.getId() == boQuaId) {
                continue;
            }
            if (coTrungGio(gioBatDau, gioKetThuc, item.getStartTime(), item.getEndTime())) {
                return "Lịch học bị trùng với môn \"" + item.getSubjectName()
                        + "\" (" + item.getStartTime() + " - " + item.getEndTime() + ")";
            }
        }
        return null;
    }

    /**
     * Kiểm tra hai khung giờ [batDauA, ketThucA) và [batDauB, ketThucB) có giao nhau hay không.
     * Cho phép các tiết học liền kề (VD: 08:00 - 10:00 và 10:00 - 12:00).
     */
    public static boolean coTrungGio(String batDauA, String ketThucA,
                                     String batDauB, String ketThucB) {
        int[] a1 = tachGioPhutChuan(batDauA);
        int[] a2 = tachGioPhutChuan(ketThucA);
        int[] b1 = tachGioPhutChuan(batDauB);
        int[] b2 = tachGioPhutChuan(ketThucB);
        if (a1 == null || a2 == null || b1 == null || b2 == null) {
            return false;
        }
        int startA = a1[0] * 60 + a1[1];
        int endA = a2[0] * 60 + a2[1];
        int startB = b1[0] * 60 + b1[1];
        int endB = b2[0] * 60 + b2[1];
        return startA < endB && startB < endA;
    }

    private List<MonHocTam> layDsTamTheoThu(int maThu) {
        List<MonHocTam> danhSach = dsMonMauTheoThu.get(maThu);
        if (danhSach == null) {
            danhSach = new ArrayList<>();
            dsMonMauTheoThu.put(maThu, danhSach);
        }
        return danhSach;
    }

    private boolean coMonTamNaoChua() {
        for (List<MonHocTam> danhSach : dsMonMauTheoThu.values()) {
            if (danhSach != null && !danhSach.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static Calendar layThuHaiCuaTuan(Calendar ngayGoc) {
        Calendar lich = xoaGioTrongNgay((Calendar) ngayGoc.clone());
        lich.setFirstDayOfWeek(Calendar.MONDAY);
        lich.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        return lich;
    }

    private static Calendar xoaGioTrongNgay(Calendar lich) {
        lich.set(Calendar.HOUR_OF_DAY, 0);
        lich.set(Calendar.MINUTE, 0);
        lich.set(Calendar.SECOND, 0);
        lich.set(Calendar.MILLISECOND, 0);
        return lich;
    }

    private static int viTriThu(int maThu) {
        for (int i = 0; i < THU_TRONG_TUAN.length; i++) {
            if (THU_TRONG_TUAN[i] == maThu) {
                return i;
            }
        }
        return 0;
    }

    public static int[] tachGioPhutChuan(String chuoiGio) {
        if (chuoiGio == null) {
            return null;
        }
        String sach = chuoiGio.trim();
        String phanGio;
        String phanPhut;
        if (sach.contains(":")) {
            String[] cacPhan = sach.split(":");
            if (cacPhan.length != 2) {
                return null;
            }
            phanGio = cacPhan[0].trim();
            phanPhut = cacPhan[1].trim();
        } else if (sach.length() == 4) {
            phanGio = sach.substring(0, 2);
            phanPhut = sach.substring(2, 4);
        } else if (sach.length() == 3) {
            phanGio = sach.substring(0, 1);
            phanPhut = sach.substring(1, 3);
        } else {
            return null;
        }

        if (phanGio.isEmpty() || phanGio.length() > 2 || phanPhut.length() != 2) {
            return null;
        }
        try {
            int gio = Integer.parseInt(phanGio);
            int phut = Integer.parseInt(phanPhut);
            if (gio >= 0 && gio <= 23 && phut >= 0 && phut <= 59) {
                return new int[]{gio, phut};
            }
        } catch (NumberFormatException ignored) {
        }
        return null;
    }

    private static int[] tachGioPhutMacDinh(String chuoiGio, int gioMacDinh, int phutMacDinh) {
        int[] ketQua = tachGioPhutChuan(chuoiGio);
        return ketQua != null ? ketQua : new int[]{gioMacDinh, phutMacDinh};
    }

    public static String dinhDangGioPhut(int gio, int phut) {
        return String.format(Locale.US, "%02d:%02d", gio, phut);
    }

    private static int tinhSoTietHoc(String gioBatDau, String gioKetThuc) {
        int[] batDau = tachGioPhutMacDinh(gioBatDau, 8, 0);
        int[] ketThuc = tachGioPhutMacDinh(gioKetThuc, 9, 0);
        int tongPhut = (ketThuc[0] * 60 + ketThuc[1]) - (batDau[0] * 60 + batDau[1]);
        return Math.max(1, (tongPhut + 25) / 50);
    }

    private static String chuanHoaMauNen(String maMau) {
        if (maMau != null) {
            for (String[] capMau : BANG_MAU_THE) {
                if (capMau[0].equalsIgnoreCase(maMau.trim())) {
                    return capMau[0];
                }
            }
        }
        return BANG_MAU_THE[0][0];
    }

    private static String timMauVienTuongUng(String mauNen) {
        for (String[] capMau : BANG_MAU_THE) {
            if (capMau[0].equalsIgnoreCase(mauNen)) {
                return capMau[1];
            }
        }
        return BANG_MAU_THE[0][1];
    }

    private int doiDp(int giaTriDp) {
        return Math.round(giaTriDp * getResources().getDisplayMetrics().density);
    }
}
