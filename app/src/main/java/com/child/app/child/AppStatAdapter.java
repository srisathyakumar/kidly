package com.child.app.child;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.child.app.R;
import java.util.List;

public class AppStatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public enum AdapterType {
        USAGE_STATS,
        MALICIOUS_SCAN,
        DATA_ANALYSIS
    }

    public interface OnItemClickListener {
        void onItemClick(String packageName);
    }

    public static abstract class AppStatItem {
        public static abstract class AppBase extends AppStatItem {
            protected final String packageName;
            public AppBase(String packageName) { this.packageName = packageName; }
            public String getPackageName() { return packageName; }
        }

        public static class Usage extends AppBase {
            private final long timeUsedMs;
            public Usage(String packageName, long timeUsedMs) {
                super(packageName);
                this.timeUsedMs = timeUsedMs;
            }
            public long getTimeUsedMs() { return timeUsedMs; }
        }

        public static class Risk extends AppBase {
            private final int riskPercent;
            private final String status;
            public Risk(String packageName, int riskPercent, String status) {
                super(packageName);
                this.riskPercent = riskPercent;
                this.status = status;
            }
            public int getRiskPercent() { return riskPercent; }
            public String getStatus() { return status; }
        }

        public static class Analysis extends AppBase {
            private final String dataValue;
            private final int progress;
            public Analysis(String packageName, String dataValue, int progress) {
                super(packageName);
                this.dataValue = dataValue;
                this.progress = progress;
            }
            public String getDataValue() { return dataValue; }
            public int getProgress() { return progress; }
        }

        public static class Record extends AppStatItem {
            private final String title;
            private final String summary;
            private final String time;
            private final boolean isScanning;
            public Record(String title, String summary, String time, boolean isScanning) {
                this.title = title;
                this.summary = summary;
                this.time = time;
                this.isScanning = isScanning;
            }
            public String getTitle() { return title; }
            public String getSummary() { return summary; }
            public String getTime() { return time; }
            public boolean isScanning() { return isScanning; }
        }
    }

    private final List<AppStatItem> items;
    private final AdapterType type;
    private final OnItemClickListener onItemClick;

    public AppStatAdapter(List<AppStatItem> items, AdapterType type, OnItemClickListener onItemClick) {
        this.items = items;
        this.type = type;
        this.onItemClick = onItemClick;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    @Override
    public int getItemViewType(int position) {
        AppStatItem item = items.get(position);
        if (item instanceof AppStatItem.Usage) return 0;
        if (item instanceof AppStatItem.Risk) return 1;
        if (item instanceof AppStatItem.Analysis) return 2;
        if (item instanceof AppStatItem.Record) return 3;
        return -1;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        switch (viewType) {
            case 0: // Usage
            case 2: // Analysis
                return new AppStatViewHolder(inflater.inflate(R.layout.item_app_stat, parent, false));
            case 1: // Risk
                return new RiskViewHolder(inflater.inflate(R.layout.app_item, parent, false));
            case 3: // Record
                return new RecordViewHolder(inflater.inflate(R.layout.scan_record_item, parent, false));
            default:
                throw new IllegalArgumentException("Invalid view type");
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        AppStatItem item = items.get(position);
        PackageManager pm = holder.itemView.getContext().getPackageManager();

        if (holder instanceof AppStatViewHolder && item instanceof AppStatItem.AppBase) {
            AppStatViewHolder h = (AppStatViewHolder) holder;
            AppStatItem.AppBase base = (AppStatItem.AppBase) item;
            setupAppInfo(pm, base.getPackageName(), h.imgIcon, h.txtName);
            
            h.divider.setVisibility(position == getItemCount() - 1 ? View.GONE : View.VISIBLE);
            
            if (item instanceof AppStatItem.Usage) {
                h.txtValue.setText(formatTime(((AppStatItem.Usage) item).getTimeUsedMs()));
                h.progress.setVisibility(View.GONE);
            } else if (item instanceof AppStatItem.Analysis) {
                AppStatItem.Analysis analysis = (AppStatItem.Analysis) item;
                h.txtValue.setText(analysis.getDataValue());
                h.progress.setVisibility(View.VISIBLE);
                h.progress.setProgress(analysis.getProgress());
            }

            holder.itemView.setOnClickListener(v -> {
                if (onItemClick != null) onItemClick.onItemClick(base.getPackageName());
            });
        } else if (holder instanceof RiskViewHolder && item instanceof AppStatItem.Risk) {
            AppStatItem.Risk risk = (AppStatItem.Risk) item;
            RiskViewHolder h = (RiskViewHolder) holder;
            setupAppInfo(pm, risk.getPackageName(), h.imgIcon, h.txtName);
            h.txtRisk.setText("Risk: " + risk.getRiskPercent() + "%");
            h.txtStatus.setText(risk.getStatus());
            
            int statusColor = risk.getStatus().equalsIgnoreCase("MALICIOUS") ? Color.parseColor("#E53935") : Color.parseColor("#00C853");
            h.txtStatus.setTextColor(statusColor);
            
            h.btnUninstall.setOnClickListener(v -> {
                Intent intent = new Intent(Intent.ACTION_DELETE);
                intent.setData(Uri.parse("package:" + risk.getPackageName()));
                v.getContext().startActivity(intent);
            });
        } else if (holder instanceof RecordViewHolder && item instanceof AppStatItem.Record) {
            AppStatItem.Record record = (AppStatItem.Record) item;
            RecordViewHolder h = (RecordViewHolder) holder;
            h.txtTitle.setText(record.getTitle());
            h.txtSummary.setText(record.getSummary());
            h.txtTime.setText(record.getTime());
            h.loadingSpinner.setVisibility(record.isScanning() ? View.VISIBLE : View.GONE);
        }
    }

    private void setupAppInfo(PackageManager pm, String pkg, ImageView icon, TextView name) {
        try {
            ApplicationInfo appInfo = pm.getApplicationInfo(pkg, 0);
            name.setText(pm.getApplicationLabel(appInfo).toString());
            if (icon != null) icon.setImageDrawable(pm.getApplicationIcon(appInfo));
        } catch (Exception e) {
            name.setText(pkg);
            if (icon != null) icon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
    }

    private String formatTime(long timeMs) {
        long totalSeconds = timeMs / 1000;
        long minutes = totalSeconds / 60;
        long hours = minutes / 60;
        long remMinutes = minutes % 60;

        if (hours > 0) {
            return (remMinutes == 0) ? hours + "h" : hours + "h " + remMinutes + "m";
        }
        if (minutes > 0) {
            return minutes + "m";
        }
        return (totalSeconds % 60) + "s";
    }

    public static class AppStatViewHolder extends RecyclerView.ViewHolder {
        ImageView imgIcon;
        TextView txtName, txtValue;
        ProgressBar progress;
        View divider;
        public AppStatViewHolder(View v) {
            super(v);
            imgIcon = v.findViewById(R.id.imgAppIcon);
            txtName = v.findViewById(R.id.txtAppName);
            txtValue = v.findViewById(R.id.txtStatValue);
            progress = v.findViewById(R.id.progressStats);
            divider = v.findViewById(R.id.divider);
        }
    }

    public static class RiskViewHolder extends RecyclerView.ViewHolder {
        ImageView imgIcon;
        TextView txtName, txtRisk, txtStatus;
        View btnUninstall;
        public RiskViewHolder(View v) {
            super(v);
            imgIcon = v.findViewById(R.id.imgAppIcon);
            txtName = v.findViewById(R.id.txtAppLabel);
            txtRisk = v.findViewById(R.id.txtRiskLevel);
            txtStatus = v.findViewById(R.id.txtRiskBadge);
            btnUninstall = v.findViewById(R.id.btnAction);
        }
    }

    public static class RecordViewHolder extends RecyclerView.ViewHolder {
        TextView txtTitle, txtSummary, txtTime;
        ProgressBar loadingSpinner;
        public RecordViewHolder(View v) {
            super(v);
            txtTitle = v.findViewById(R.id.record_type_name);
            txtSummary = v.findViewById(R.id.record_content);
            txtTime = v.findViewById(R.id.record_time);
            loadingSpinner = v.findViewById(R.id.loading_animation);
        }
    }
}
