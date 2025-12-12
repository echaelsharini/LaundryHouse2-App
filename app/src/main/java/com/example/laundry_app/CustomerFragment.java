package com.example.laundry_app; // ganti sesuai package Anda

import android.app.AlertDialog;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.textfield.TextInputLayout;
import java.util.ArrayList;
import java.util.List;

public class CustomerFragment extends Fragment {

    private TextInputLayout tilName, tilAddress, tilPhone;
    private EditText etName, etAddress, etPhone;
    private Button btnSave, btnCancel;
    private RecyclerView recyclerView;
    private DatabaseHelper dbHelper;
    private CustomerAdapter customerAdapter;
    private List<Customer> customerList = new ArrayList<>();
    private long customerIdToUpdate = -1; // -1 = add mode

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_customer, container, false);

        dbHelper = new DatabaseHelper(getContext());

        tilName = view.findViewById(R.id.til_customer_name);
        tilAddress = view.findViewById(R.id.til_customer_address);
        tilPhone = view.findViewById(R.id.til_customer_phone);
        etName = view.findViewById(R.id.et_customer_name);
        etAddress = view.findViewById(R.id.et_customer_address);
        etPhone = view.findViewById(R.id.et_customer_phone);
        btnSave = view.findViewById(R.id.btn_save_customer);
        btnCancel = view.findViewById(R.id.btn_cancel_update);
        recyclerView = view.findViewById(R.id.recycler_view_customers);

        setupRecyclerView();
        loadCustomersFromDB();

        // Tombol selalu aktif — validasi hanya saat tombol ditekan
        btnSave.setOnClickListener(v -> saveOrUpdateCustomer());
        btnCancel.setOnClickListener(v -> switchToAddMode());

        switchToAddMode(); // default: Add mode
        return view;
    }

    private void setupRecyclerView() {
        customerAdapter = new CustomerAdapter(customerList);
        recyclerView.setLayoutManager(new LinearLayoutManager(getContext()));
        recyclerView.setAdapter(customerAdapter);

        customerAdapter.setOnItemClickListener(new CustomerAdapter.OnItemClickListener() {
            @Override
            public void onEditClick(int position) {
                switchToUpdateMode(customerList.get(position));
            }

            @Override
            public void onDeleteClick(int position) {
                showDeleteConfirmationDialog(customerList.get(position));
            }
        });
    }

    private void loadCustomersFromDB() {
        if (getContext() == null) return;
        List<Customer> newCustomers = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT * FROM " + DatabaseHelper.TABLE_CUSTOMERS, null);

        if (cursor.moveToFirst()) {
            do {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ID));
                String name = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CUSTOMER_NAME));
                String address = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CUSTOMER_ADDRESS));
                String phone = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CUSTOMER_PHONE));
                newCustomers.add(new Customer(id, name, address, phone));
            } while (cursor.moveToNext());
        }
        cursor.close();
        db.close();

        customerAdapter.updateData(newCustomers);
        customerList.clear();
        customerList.addAll(newCustomers);
    }

    private void saveOrUpdateCustomer() {
        if (customerIdToUpdate == -1) {
            addCustomer();
        } else {
            updateCustomer();
        }
    }

    private void addCustomer() {
        if (getContext() == null) return;

        String name = etName.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        // Reset error lama
        clearAllErrors();

        // Validasi semua field sekaligus; jika gagal -> fokus ke field pertama yang error
        if (!validateAllAndFocus(name, address, phone)) {
            Toast.makeText(getContext(), "Periksa kembali data sebelum disimpan.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Simpan
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COLUMN_CUSTOMER_NAME, name);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_ADDRESS, address);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_PHONE, phone);

        long newRowId = db.insert(DatabaseHelper.TABLE_CUSTOMERS, null, values);

        if (newRowId != -1) {
            Toast.makeText(getContext(), "Pelanggan berhasil ditambahkan!", Toast.LENGTH_SHORT).show();
            clearFields();
            loadCustomersFromDB();
        } else {
            Toast.makeText(getContext(), "Gagal menambahkan pelanggan.", Toast.LENGTH_SHORT).show();
        }
        db.close();
    }

    private void updateCustomer() {
        if (getContext() == null) return;

        String name = etName.getText().toString().trim();
        String address = etAddress.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();

        // Reset error lama
        clearAllErrors();

        if (!validateAllAndFocus(name, address, phone)) {
            Toast.makeText(getContext(), "Periksa kembali data sebelum diperbarui.", Toast.LENGTH_SHORT).show();
            return;
        }

        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COLUMN_CUSTOMER_NAME, name);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_ADDRESS, address);
        values.put(DatabaseHelper.COLUMN_CUSTOMER_PHONE, phone);

        int rowsAffected = db.update(DatabaseHelper.TABLE_CUSTOMERS, values, DatabaseHelper.COLUMN_ID + "=?", new String[]{String.valueOf(customerIdToUpdate)});
        db.close();

        if (rowsAffected > 0) {
            Toast.makeText(getContext(), "Data pelanggan berhasil diperbarui.", Toast.LENGTH_SHORT).show();
            switchToAddMode();
            loadCustomersFromDB();
        } else {
            Toast.makeText(getContext(), "Gagal memperbarui data.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showDeleteConfirmationDialog(Customer customer) {
        new AlertDialog.Builder(getContext())
                .setTitle("Hapus Pelanggan")
                .setMessage("Apakah Anda yakin ingin menghapus " + customer.getName() + "?")
                .setPositiveButton("Hapus", (dialog, which) -> deleteCustomer(customer.getId()))
                .setNegativeButton("Batal", null)
                .show();
    }

    private void deleteCustomer(long id) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        int rowsAffected = db.delete(DatabaseHelper.TABLE_CUSTOMERS, DatabaseHelper.COLUMN_ID + "=?", new String[]{String.valueOf(id)});
        db.close();

        if (rowsAffected > 0) {
            Toast.makeText(getContext(), "Pelanggan berhasil dihapus.", Toast.LENGTH_SHORT).show();
            loadCustomersFromDB();
        } else {
            Toast.makeText(getContext(), "Gagal menghapus pelanggan.", Toast.LENGTH_SHORT).show();
        }
    }

    private void switchToUpdateMode(Customer customer) {
        customerIdToUpdate = customer.getId();
        etName.setText(customer.getName());
        etAddress.setText(customer.getAddress());
        etPhone.setText(customer.getPhone());
        btnSave.setText("Perbarui Pelanggan");
        btnCancel.setVisibility(View.VISIBLE);
        clearAllErrors(); // jangan tampilkan error sampai tombol ditekan
    }

    private void switchToAddMode() {
        customerIdToUpdate = -1;
        clearFields();
        btnSave.setText("Tambah Pelanggan");
        btnCancel.setVisibility(View.GONE);
        clearAllErrors(); // sebelum tombol ditekan tidak ada notifikasi
    }

    private void clearFields() {
        etName.setText("");
        etAddress.setText("");
        etPhone.setText("");
        clearAllErrors();
    }

    private void clearAllErrors() {
        if (tilName != null) tilName.setError(null);
        if (tilAddress != null) tilAddress.setError(null);
        if (tilPhone != null) tilPhone.setError(null);
    }

    // ---------------- Validation helpers ----------------

    /**
     * Validasi semua field. Jika ada error, tampilkan di TextInputLayout masing-masing
     * dan set focus ke field pertama yang error. Kembalikan false kalau ada error.
     *
     * Untuk telepon: semua tipe error (kosong/huruf/terlalu pendek/terlalu panjang)
     * akan menampilkan pesan tunggal: "Periksa kembali nomor telepon"
     */
    private boolean validateAllAndFocus(String name, String address, String phone) {
        boolean valid = true;
        View firstInvalid = null;

        // Nama
        if (name.isEmpty()) {
            tilName.setError("Nama tidak boleh kosong");
            valid = false;
            if (firstInvalid == null) firstInvalid = etName;
        } else if (!isNameValid(name)) {
            tilName.setError("Nama harus huruf (tanpa angka/simbol)");
            valid = false;
            if (firstInvalid == null) firstInvalid = etName;
        } else {
            tilName.setError(null);
        }

        // Alamat
        if (address.isEmpty()) {
            tilAddress.setError("Alamat tidak boleh kosong");
            valid = false;
            if (firstInvalid == null) firstInvalid = etAddress;
        } else {
            tilAddress.setError(null);
        }

        // TELEPON: gabungkan semua error menjadi 1 pesan
        if (phone.isEmpty() || !phone.matches("\\d+") || phone.length() < 7 || phone.length() > 15) {
            tilPhone.setError("Periksa kembali nomor telepon");
            valid = false;
            if (firstInvalid == null) firstInvalid = etPhone;
        } else {
            tilPhone.setError(null);
        }

        if (!valid && firstInvalid != null) {
            firstInvalid.requestFocus();
        }

        return valid;
    }

    // Nama harus huruf (boleh spasi, titik, apostrof, hyphen).
    private boolean isNameValid(String name) {
        if (name.isEmpty()) return false;
        return name.matches("^[\\p{L} .'-]+$");
    }
}
