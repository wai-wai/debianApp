package com.agentos.vmprobe;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * 3.4.80：应用内更新下载好的 APK 交给系统安装器读取。
 * 工程不引 AndroidX，所以自己写个最小 ContentProvider（只读 filesDir/update/ 下的文件）。
 */
public class ApkProvider extends ContentProvider {
    public static final String AUTHORITY = "com.agentos.vmprobe.apkprovider";

    @Override
    public boolean onCreate() {
        return true;
    }

    private File resolve(Uri uri) throws FileNotFoundException {
        java.util.List<String> segs = uri == null ? null : uri.getPathSegments();
        if (segs == null || segs.isEmpty()) throw new FileNotFoundException("empty");
        File base = new File(getContext().getFilesDir(), "update");
        File f = base;
        for (String seg : segs) {
            if (seg == null || seg.isEmpty() || seg.contains("/") || seg.contains("\\")
                    || ".".equals(seg) || "..".equals(seg)) {
                throw new FileNotFoundException("bad name");
            }
            f = new File(f, seg);
        }
        try {
            String basePath = base.getCanonicalPath() + File.separator;
            if (!f.getCanonicalPath().startsWith(basePath)) throw new FileNotFoundException("outside");
        } catch (java.io.IOException e) {
            throw new FileNotFoundException("bad path");
        }
        if (!f.exists() || !f.isFile()) throw new FileNotFoundException(f.getName());
        return f;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (mode != null && mode.contains("w")) throw new FileNotFoundException("read only");
        return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        try {
            File f = resolve(uri);
            String[] cols = projection != null ? projection
                    : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
            MatrixCursor c = new MatrixCursor(cols, 1);
            Object[] vals = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) {
                if (OpenableColumns.DISPLAY_NAME.equals(cols[i])) vals[i] = f.getName();
                else if (OpenableColumns.SIZE.equals(cols[i])) vals[i] = f.length();
                else vals[i] = null;
            }
            c.addRow(vals);
            return c;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override
    public String getType(Uri uri) {
        return "application/vnd.android.package-archive";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}