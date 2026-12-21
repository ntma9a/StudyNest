package com.example.studynest.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.studynest.MainActivity;
import com.example.studynest.R;
import com.example.studynest.ThongBaoActivity;
import com.example.studynest.data.FirebaseCloudSync;
import com.example.studynest.data.StudyNestDbHelper;
import com.example.studynest.model.TaskItem;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Màn hình Danh sách việc cần làm:
 * - Hiển thị các công việc chưa hoàn thành, lọc theo Tất cả / Học tập / Khác và tìm kiếm.
 * - Thêm công việc bằng AlertDialog ("Thêm công việc") với thời hạn (ngày, tháng, giờ, phút),
 *   mức độ quan trọng theo màu sắc (Đỏ = Quan trọng, Xanh = Bình thường) và phân loại (Học tập / Khác).
 * - Khi tích hoàn thành công việc sẽ lưu trạng thái và ẩn khỏi màn hình.
 */
public class DanhSachViecCanLam extends Fragment {

    private static final String BO_LOC_TAT_CA = "ALL";
    private static final String BO_LOC_HOC_TAP = TaskItem.CATEGORY_STUDY;
    private static final String BO_LOC_KHAC = TaskItem.CATEGORY_OTHER;

    private final SimpleDateFormat dinhDangNgayDb = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private final SimpleDateFormat dinhDangNgayHienThi = new SimpleDateFormat("dd/MM", Locale.getDefault());

    private StudyNestDbHelper coSoDuLieu;
    private String maNguoiDung = "guest";

    private MaterialButton nutLocTatCa;
    private MaterialButton nutLocHocTap;
    private MaterialButton nutLocKhac;
    private EditText oTimKiem;
    private LinearLayout khungDanhSachCongViec;

    private String boLocHienTai = BO_LOC_TAT_CA;
    private String tuKhoaTimKiem = "";
    private final FirebaseCloudSync.SyncListener suKienDongBoCloud = () -> {
        if (isAdded() && coSoDuLieu != null) {
            taiLaiDanhSach();
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.listcv, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        MainActivity.bindBackToHome(this, view, R.id.btn_back_tasks);

        coSoDuLieu = new StudyNestDbHelper(requireContext());
        FirebaseUser nguoiDung = FirebaseAuth.getInstance().getCurrentUser();
        maNguoiDung = nguoiDung != null ? nguoiDung.getUid() : "guest";

        anhXaGiaoDien(view);
        ganSuKien(view);
        capNhatNutBoLoc();
        taiLaiDanhSach();
    }

    @Override
    public void onStart() {
        super.onStart();
        FirebaseCloudSync.addListener(suKienDongBoCloud);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (coSoDuLieu != null) {
            taiLaiDanhSach();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        FirebaseCloudSync.removeListener(suKienDongBoCloud);
    }

    private void anhXaGiaoDien(@NonNull View goc) {
        nutLocTatCa = goc.findViewById(R.id.btn_filter_all);
        nutLocHocTap = goc.findViewById(R.id.btn_filter_study);
        nutLocKhac = goc.findViewById(R.id.btn_filter_other);
        oTimKiem = goc.findViewById(R.id.et_search_task);
        khungDanhSachCongViec = goc.findViewById(R.id.ll_task_list);
    }

    private void ganSuKien(@NonNull View goc) {
        nutLocTatCa.setOnClickListener(v -> chonBoLoc(BO_LOC_TAT_CA));
        nutLocHocTap.setOnClickListener(v -> chonBoLoc(BO_LOC_HOC_TAP));
        nutLocKhac.setOnClickListener(v -> chonBoLoc(BO_LOC_KHAC));

        ImageButton nutTimKiem = goc.findViewById(R.id.btn_search_task);
        nutTimKiem.setOnClickListener(v -> {
            if (oTimKiem.getVisibility() == View.VISIBLE) {
                oTimKiem.setText("");
                oTimKiem.setVisibility(View.GONE);
            } else {
                oTimKiem.setVisibility(View.VISIBLE);
                oTimKiem.requestFocus();
            }
        });

        oTimKiem.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tuKhoaTimKiem = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                taiLaiDanhSach();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        MaterialButton nutThemCongViec = goc.findViewById(R.id.btn_add_new_task);
        nutThemCongViec.setOnClickListener(v -> moHopThoaiCongViec(null));
    }

    private void chonBoLoc(String boLocMoi) {
        boLocHienTai = boLocMoi;
        capNhatNutBoLoc();
        taiLaiDanhSach();
    }

    private void capNhatNutBoLoc() {
        apDungMauNutBoLoc(nutLocTatCa, BO_LOC_TAT_CA.equals(boLocHienTai));
        apDungMauNutBoLoc(nutLocHocTap, BO_LOC_HOC_TAP.equals(boLocHienTai));
        apDungMauNutBoLoc(nutLocKhac, BO_LOC_KHAC.equals(boLocHienTai));
    }

    private void apDungMauNutBoLoc(MaterialButton nut, boolean dangChon) {
        int mauNen = ContextCompat.getColor(
                requireContext(),
                dangChon ? R.color.pink_pastel_dark : R.color.yellow_pastel_light
        );
        int mauChu = ContextCompat.getColor(
                requireContext(),
                dangChon ? R.color.white : R.color.text_primary
        );
        nut.setBackgroundTintList(ColorStateList.valueOf(mauNen));
        nut.setTextColor(mauChu);
    }

    private void taiLaiDanhSach() {
        List<TaskItem> tatCaChuaXong = coSoDuLieu.getPendingTasks(maNguoiDung);
        khungDanhSachCongViec.removeAllViews();
        LayoutInflater boNap = LayoutInflater.from(requireContext());
        String homNayDb = StudyNestDbHelper.getTodayDateString();

        int soLuongHienThi = 0;
        View duongKeCuoi = null;

        for (TaskItem congViec : tatCaChuaXong) {
            if (!khopBoLoc(congViec)) {
                continue;
            }
            View dongCongViec = boNap.inflate(R.layout.item_task, khungDanhSachCongViec, false);
            CheckBox cbHoanThanh = dongCongViec.findViewById(R.id.cb_task_done);
            TextView tvTenViec = dongCongViec.findViewById(R.id.tv_task_title);
            TextView tvThoiHan = dongCongViec.findViewById(R.id.tv_task_time);
            TextView tvMucDo = dongCongViec.findViewById(R.id.tv_task_priority);
            View duongKe = dongCongViec.findViewById(R.id.v_task_divider);

            tvTenViec.setText(congViec.getTitle());
            tvThoiHan.setText(dinhDangThoiHan(congViec, homNayDb));
            hienThiNhanMucDo(tvMucDo, congViec.getPriority());

            cbHoanThanh.setOnCheckedChangeListener(null);
            cbHoanThanh.setChecked(false);
            cbHoanThanh.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    coSoDuLieu.updateTaskDoneStatus(congViec.getId(), true);
                    if (getContext() != null) {
                        ThongBaoActivity.huyLichNhacGhiChu(requireContext(), (int) congViec.getId());
                        ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
                    }
                    buttonView.post(() -> {
                        if (!isAdded()) {
                            return;
                        }
                        taiLaiDanhSach();
                        Toast.makeText(
                                requireContext(),
                                "Đã hoàn thành: " + congViec.getTitle(),
                                Toast.LENGTH_SHORT
                        ).show();
                    });
                }
            });

            dongCongViec.setLongClickable(true);
            dongCongViec.setOnLongClickListener(v -> {
                moMenuCongViec(congViec);
                return true;
            });

            duongKeCuoi = duongKe;
            khungDanhSachCongViec.addView(dongCongViec);
            soLuongHienThi++;
        }

        if (duongKeCuoi != null) {
            duongKeCuoi.setVisibility(View.GONE);
        }

        if (soLuongHienThi == 0) {
            TextView tvTrong = new TextView(requireContext());
            tvTrong.setText("Không có công việc nào cần làm.\nBấm + Thêm công việc để tạo mới!");
            tvTrong.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
            tvTrong.setTextSize(14f);
            tvTrong.setGravity(Gravity.CENTER);
            int pad = Math.round(28 * getResources().getDisplayMetrics().density);
            tvTrong.setPadding(pad, pad, pad, pad);
            khungDanhSachCongViec.addView(tvTrong);
        }
    }

    private boolean khopBoLoc(TaskItem congViec) {
        if (!BO_LOC_TAT_CA.equals(boLocHienTai)) {
            String phanLoai = congViec.getCategory();
            if (!boLocHienTai.equals(phanLoai)) {
                return false;
            }
        }
        if (!tuKhoaTimKiem.isEmpty()) {
            String ten = congViec.getTitle() == null ? "" : congViec.getTitle().toLowerCase(Locale.getDefault());
            return ten.contains(tuKhoaTimKiem);
        }
        return true;
    }

    private String dinhDangThoiHan(TaskItem congViec, String homNayDb) {
        String ngayDb = congViec.getDueDate();
        String phanNgay;
        if (homNayDb.equals(ngayDb)) {
            phanNgay = "Hôm nay";
        } else {
            phanNgay = chuyenSangNgayThangNgan(ngayDb);
        }

        StringBuilder chuoi = new StringBuilder(phanNgay);
        String gio = congViec.getDueTime();
        if (gio != null && !gio.trim().isEmpty()) {
            chuoi.append(" • ").append(gio.trim());
        }
        String nhanLoai = TaskItem.CATEGORY_OTHER.equals(congViec.getCategory()) ? "Khác" : "Học tập";
        chuoi.append(" • ").append(nhanLoai);
        return chuoi.toString();
    }

    private String chuyenSangNgayThangNgan(String ngayDb) {
        if (ngayDb == null || ngayDb.trim().isEmpty()) {
            return "";
        }
        try {
            Date ngay = dinhDangNgayDb.parse(ngayDb);
            if (ngay != null) {
                return dinhDangNgayHienThi.format(ngay);
            }
        } catch (ParseException ignored) {
        }
        return ngayDb;
    }

    private void hienThiNhanMucDo(TextView nhanMucDo, String mucDo) {
        int mauNen;
        if (TaskItem.PRIORITY_HIGH.equals(mucDo)) {
            nhanMucDo.setText("Quan trọng");
            nhanMucDo.setTextColor(Color.parseColor("#B84E68"));
            mauNen = Color.parseColor("#FCE3EA");
        } else {
            nhanMucDo.setText("Bình thường");
            nhanMucDo.setTextColor(Color.parseColor("#477A58"));
            mauNen = Color.parseColor("#E2F1E5");
        }

        android.graphics.drawable.GradientDrawable nenNhan =
                new android.graphics.drawable.GradientDrawable();
        nenNhan.setColor(mauNen);
        nenNhan.setCornerRadius(getResources().getDisplayMetrics().density * 30f);
        nhanMucDo.setBackground(nenNhan);
        nhanMucDo.setPadding(
                Math.round(10 * getResources().getDisplayMetrics().density),
                Math.round(6 * getResources().getDisplayMetrics().density),
                Math.round(10 * getResources().getDisplayMetrics().density),
                Math.round(6 * getResources().getDisplayMetrics().density)
        );
    }

    private void moMenuCongViec(TaskItem congViec) {
        new AlertDialog.Builder(requireContext())
                .setTitle(congViec.getTitle())
                .setItems(new String[]{"Sửa", "Xóa"}, (hopThoai, luaChon) -> {
                    if (luaChon == 0) {
                        moHopThoaiCongViec(congViec);
                    } else {
                        new AlertDialog.Builder(requireContext())
                                .setTitle("Bạn có chắc chắn muốn xóa " + congViec.getTitle())
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("Xóa", (hopXacNhan, nut) -> {
                                    coSoDuLieu.deleteTask(congViec.getId());
                                    if (getContext() != null) {
                                        ThongBaoActivity.huyLichNhacGhiChu(requireContext(), (int) congViec.getId());
                                        ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
                                    }
                                    taiLaiDanhSach();
                                    Toast.makeText(
                                            requireContext(),
                                            "Đã xóa công việc",
                                            Toast.LENGTH_SHORT
                                    ).show();
                                })
                                .show();
                    }
                })
                .show();
    }

    private void moHopThoaiCongViec(@Nullable TaskItem congViecCanSua) {
        boolean laSua = congViecCanSua != null;
        View giaoDien = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_them_congviec, null);

        EditText oNhapTenViec = giaoDien.findViewById(R.id.et_task_title);
        EditText oNhapNgay = giaoDien.findViewById(R.id.et_due_day);
        EditText oNhapThang = giaoDien.findViewById(R.id.et_due_month);
        EditText oNhapGio = giaoDien.findViewById(R.id.et_due_hour);
        EditText oNhapPhut = giaoDien.findViewById(R.id.et_due_minute);
        RadioButton rbQuanTrong = giaoDien.findViewById(R.id.rb_priority_important);
        RadioButton rbBinhThuong = giaoDien.findViewById(R.id.rb_priority_normal);
        RadioButton rbHocTap = giaoDien.findViewById(R.id.rb_category_study);
        RadioButton rbKhac = giaoDien.findViewById(R.id.rb_category_other);

        if (laSua) {
            oNhapTenViec.setText(congViecCanSua.getTitle());
            if (congViecCanSua.getTitle() != null) {
                oNhapTenViec.setSelection(congViecCanSua.getTitle().length());
            }
            dienNgayThangTuDb(congViecCanSua.getDueDate(), oNhapNgay, oNhapThang);
            dienGioPhutTuDb(congViecCanSua.getDueTime(), oNhapGio, oNhapPhut);

            if (TaskItem.PRIORITY_HIGH.equals(congViecCanSua.getPriority())) {
                rbQuanTrong.setChecked(true);
            } else {
                rbBinhThuong.setChecked(true);
            }

            if (TaskItem.CATEGORY_OTHER.equals(congViecCanSua.getCategory())) {
                rbKhac.setChecked(true);
            } else {
                rbHocTap.setChecked(true);
            }
        } else {
            Calendar hienTai = Calendar.getInstance();
            oNhapNgay.setText(String.format(Locale.US, "%02d", hienTai.get(Calendar.DAY_OF_MONTH)));
            oNhapThang.setText(String.format(Locale.US, "%02d", hienTai.get(Calendar.MONTH) + 1));
        }

        TextView tieuDeDialog = giaoDien.findViewById(R.id.tv_task_dialog_title);
        tieuDeDialog.setText(laSua ? "Sửa công việc" : "Thêm công việc");
        Button nutHuyDialog = giaoDien.findViewById(R.id.btn_task_dialog_cancel);
        Button nutXacNhanDialog = giaoDien.findViewById(R.id.btn_task_dialog_confirm);
        nutXacNhanDialog.setText(laSua ? "Lưu" : "OK");

        AlertDialog hopThoai = new AlertDialog.Builder(requireContext())
                .setView(giaoDien)
                .create();

        nutHuyDialog.setOnClickListener(v -> hopThoai.dismiss());

        if (hopThoai.getWindow() != null) {
            hopThoai.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        }

        nutXacNhanDialog.setOnClickListener(v -> {
                if (!isAdded()) {
                    hopThoai.dismiss();
                    return;
                }
                String tenCongViec = oNhapTenViec.getText().toString().trim();
                if (tenCongViec.isEmpty()) {
                    oNhapTenViec.setError("Vui lòng nhập việc cần làm");
                    oNhapTenViec.requestFocus();
                    return;
                }

                Integer ngay = docSoNguyen(oNhapNgay, 1, 31, "Ngày 1-31");
                if (ngay == null) {
                    return;
                }
                Integer thang = docSoNguyen(oNhapThang, 1, 12, "Tháng 1-12");
                if (thang == null) {
                    return;
                }
                Integer gio = docSoNguyen(oNhapGio, 0, 23, "Giờ 0-23");
                if (gio == null) {
                    return;
                }
                Integer phut = docSoNguyen(oNhapPhut, 0, 59, "Phút 0-59");
                if (phut == null) {
                    return;
                }

                int nam = layNamChoCongViec(congViecCanSua);
                String ngayDb = kiemTraVaDinhDangNgay(nam, thang, ngay);
                if (ngayDb == null) {
                    oNhapNgay.setError("Ngày/tháng không hợp lệ");
                    oNhapNgay.requestFocus();
                    Toast.makeText(
                            requireContext(),
                            "Ngày " + ngay + "/" + thang + " không hợp lệ",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }

                String gioDb = String.format(Locale.US, "%02d:%02d", gio, phut);
                String mucDo = rbQuanTrong.isChecked() ? TaskItem.PRIORITY_HIGH : TaskItem.PRIORITY_MEDIUM;
                String phanLoai = rbHocTap.isChecked() ? TaskItem.CATEGORY_STUDY : TaskItem.CATEGORY_OTHER;

                if (laSua) {
                    coSoDuLieu.updateTask(
                            congViecCanSua.getId(),
                            tenCongViec,
                            ngayDb,
                            gioDb,
                            mucDo,
                            phanLoai
                    );
                    if (getContext() != null) {
                        ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
                    }
                    Toast.makeText(requireContext(), "Đã cập nhật công việc", Toast.LENGTH_SHORT).show();
                } else {
                    coSoDuLieu.insertTask(maNguoiDung, tenCongViec, ngayDb, gioDb, mucDo, phanLoai);
                    if (getContext() != null) {
                        ThongBaoActivity.dongBoLichNhacTuDatabase(requireContext());
                    }
                    Toast.makeText(requireContext(), "Đã thêm công việc mới", Toast.LENGTH_SHORT).show();
                }
                hopThoai.dismiss();
                taiLaiDanhSach();
            });

        hopThoai.show();
        if (hopThoai.getWindow() != null) {
            hopThoai.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
    }

    private void dienNgayThangTuDb(String ngayDb, EditText oNgay, EditText oThang) {
        Calendar lich = Calendar.getInstance();
        if (ngayDb != null && !ngayDb.trim().isEmpty()) {
            try {
                Date ngay = dinhDangNgayDb.parse(ngayDb.trim());
                if (ngay != null) {
                    lich.setTime(ngay);
                }
            } catch (ParseException ignored) {
            }
        }
        oNgay.setText(String.format(Locale.US, "%02d", lich.get(Calendar.DAY_OF_MONTH)));
        oThang.setText(String.format(Locale.US, "%02d", lich.get(Calendar.MONTH) + 1));
    }

    private void dienGioPhutTuDb(String gioDb, EditText oGio, EditText oPhut) {
        if (gioDb != null && gioDb.contains(":")) {
            String[] cacPhan = gioDb.trim().split(":");
            if (cacPhan.length == 2) {
                oGio.setText(cacPhan[0].trim());
                oPhut.setText(cacPhan[1].trim());
                return;
            }
        }
        oGio.setText("08");
        oPhut.setText("00");
    }

    private int layNamChoCongViec(@Nullable TaskItem congViec) {
        if (congViec != null && congViec.getDueDate() != null) {
            try {
                Date ngay = dinhDangNgayDb.parse(congViec.getDueDate().trim());
                if (ngay != null) {
                    Calendar lich = Calendar.getInstance();
                    lich.setTime(ngay);
                    return lich.get(Calendar.YEAR);
                }
            } catch (ParseException ignored) {
            }
        }
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    @Nullable
    private Integer docSoNguyen(EditText oNhap, int min, int max, String loiNhan) {
        String chuoi = oNhap.getText().toString().trim();
        if (chuoi.isEmpty()) {
            oNhap.setError(loiNhan);
            oNhap.requestFocus();
            return null;
        }
        try {
            int giaTri = Integer.parseInt(chuoi);
            if (giaTri < min || giaTri > max) {
                oNhap.setError(loiNhan);
                oNhap.requestFocus();
                return null;
            }
            return giaTri;
        } catch (NumberFormatException e) {
            oNhap.setError(loiNhan);
            oNhap.requestFocus();
            return null;
        }
    }

    @Nullable
    private String kiemTraVaDinhDangNgay(int nam, int thangMotDenMuoiHai, int ngay) {
        Calendar lich = Calendar.getInstance();
        lich.setLenient(false);
        lich.set(nam, thangMotDenMuoiHai - 1, ngay, 0, 0, 0);
        lich.set(Calendar.MILLISECOND, 0);
        try {
            return dinhDangNgayDb.format(lich.getTime());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
