package com.child.app.child;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.child.app.R;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class MaliciousAppActivity extends AppCompatActivity {

    private ScanCircleVisualizer scanCircleVisualizer;
    private TextView txtResultTitle;
    private TextView txtResultDesc;
    private View resultSummaryLayout;
    private View percentLayout;
    private ImageView resultCheckIcon;
    private ConstraintLayout scanDashboardRoot;
    
    private View prePostScanView;
    private CircularProgressIndicator scanProgressIndicator;
    private TextView txtScanPercent;
    private TextView txtScanningStatus;
    private TextView txtItemsScanned;
    private ProgressBar recordSpinner;
    private View btnScan;
    private View btnCancel;
    private RecyclerView rvMaliciousApps;
    private View cardScanRecord;
    private View txtScanRecordsHeader;
    private View manualOptimisationSection;
    private View btnDisableManual;
    
    private List<MaliciousAppsAdapter.ScanItem> scanItems = new ArrayList<>();
    private MaliciousAppsAdapter maliciousAppsAdapter;
    private boolean isScanning = false;
    private int blueColor = Color.parseColor("#64B5F6");
    private int greenColor = Color.parseColor("#00C853");
    private int redColor = Color.parseColor("#E53935");
    private android.animation.ArgbEvaluator argbEvaluator = new android.animation.ArgbEvaluator();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Enable edge-to-edge
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            WindowManager.LayoutParams layoutParams = getWindow().getAttributes();
            layoutParams.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(layoutParams);
        }
        
        setContentView(R.layout.malicious);

        handleWindowInsets();

        prePostScanView = findViewById(R.id.prePostScanView);
        scanDashboardRoot = findViewById(R.id.scanDashboardRoot);
        scanProgressIndicator = findViewById(R.id.scanProgressIndicator);
        txtScanPercent = findViewById(R.id.txtScanPercent);
        txtScanningStatus = findViewById(R.id.txtScanningStatus);
        txtItemsScanned = findViewById(R.id.txtItemsScanned);
        recordSpinner = findViewById(R.id.recordSpinner);
        btnScan = findViewById(R.id.btnScan);
        btnCancel = findViewById(R.id.btnCancel);
        rvMaliciousApps = findViewById(R.id.rvMaliciousApps);
        cardScanRecord = findViewById(R.id.cardScanRecord);
        txtScanRecordsHeader = findViewById(R.id.txtScanRecordsHeader);
        manualOptimisationSection = findViewById(R.id.manualOptimisationSection);
        btnDisableManual = findViewById(R.id.btnDisableManual);
        scanCircleVisualizer = findViewById(R.id.scanCircleVisualizer);
        txtResultTitle = findViewById(R.id.txtResultTitle);
        txtResultDesc = findViewById(R.id.txtResultDesc);
        resultSummaryLayout = findViewById(R.id.resultSummaryLayout);
        percentLayout = findViewById(R.id.percentLayout);
        resultCheckIcon = findViewById(R.id.resultCheckIcon);

        maliciousAppsAdapter = new MaliciousAppsAdapter(scanItems);
        rvMaliciousApps.setLayoutManager(new LinearLayoutManager(this));
        rvMaliciousApps.setAdapter(maliciousAppsAdapter);

        // Add slide-in animation to RecyclerView
        android.view.animation.Animation animation = android.view.animation.AnimationUtils.loadAnimation(this, android.R.anim.slide_in_left);
        android.view.animation.LayoutAnimationController controller = new android.view.animation.LayoutAnimationController(animation);
        controller.setDelay(0.1f);
        rvMaliciousApps.setLayoutAnimation(controller);

        btnScan.setOnClickListener(v -> startScan());
        btnCancel.setOnClickListener(v -> stopScan());
        
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnMore).setOnClickListener(v -> showMoreMenu(v));

        btnDisableManual.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
            } catch (Exception e) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });
        
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkDeveloperOptions();
    }

    private void checkDeveloperOptions() {
        int devOptionsEnabled = Settings.Global.getInt(getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
        if (devOptionsEnabled == 0) {
            manualOptimisationSection.setVisibility(View.GONE);
        } else {
            manualOptimisationSection.setVisibility(View.VISIBLE);
        }
    }

    private void showMoreMenu(View v) {
        PopupMenu popup = new PopupMenu(this, v);
        popup.getMenu().add("Delete scan records");
        popup.setOnMenuItemClickListener(item -> {
            if (item.getTitle() != null && item.getTitle().equals("Delete scan records")) {
                deleteScanRecords();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void deleteScanRecords() {
        if (cardScanRecord != null) cardScanRecord.setVisibility(View.GONE);
        if (txtScanRecordsHeader != null) txtScanRecordsHeader.setVisibility(View.GONE);
    }

    private void handleWindowInsets() {
        View mainView = findViewById(R.id.main);
        View headerLayout = findViewById(R.id.headerLayout);
        View bottomActionContainer = findViewById(R.id.bottomActionContainer);

        ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            
            headerLayout.setPadding(headerLayout.getPaddingLeft(), 
                    systemBars.top, 
                    headerLayout.getPaddingRight(), 
                    headerLayout.getPaddingBottom());
            
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) bottomActionContainer.getLayoutParams();
            lp.bottomMargin = systemBars.bottom;
            bottomActionContainer.setLayoutParams(lp);
            
            return insets;
        });
    }

    private void stopScan() {
        isScanning = false;
        onScanComplete();
    }

    private void startScan() {
        if (isScanning) return;
        isScanning = true;
        
        prePostScanView.setVisibility(View.GONE);
        
        btnScan.setVisibility(View.GONE);
        btnCancel.setVisibility(View.VISIBLE);
        
        rvMaliciousApps.setVisibility(View.VISIBLE);
        scanItems.clear();
        // Add the active 'Manual scan' item at the top
        scanItems.add(new MaliciousAppsAdapter.ScanItem.Record("Manual scan", "0 items scanned", "", true));
        maliciousAppsAdapter.notifyDataSetChanged();
        
        scanCircleVisualizer.setWaveColor(blueColor);
        scanCircleVisualizer.startScan();
        scanProgressIndicator.setIndicatorColor(blueColor);
        
        // Reset dashboard for scan
        percentLayout.setVisibility(View.VISIBLE);
        percentLayout.setAlpha(1.0f);
        resultSummaryLayout.setVisibility(View.GONE);
        resultSummaryLayout.setAlpha(0);
        resultCheckIcon.setAlpha(0);
        txtScanningStatus.setVisibility(View.VISIBLE);
        txtScanningStatus.setAlpha(1.0f);
        
        // Reset scanContainer position and scale
        View scanContainer = findViewById(R.id.scanContainer);
        scanContainer.setScaleX(1.0f);
        scanContainer.setScaleY(1.0f);
        
        androidx.constraintlayout.widget.ConstraintSet resetSet = new androidx.constraintlayout.widget.ConstraintSet();
        resetSet.clone(scanDashboardRoot);
        resetSet.centerHorizontally(R.id.scanContainer, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID);
        resetSet.applyTo(scanDashboardRoot);

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
        List<ApplicationInfo> userApps = new ArrayList<>();
        for (ApplicationInfo app : apps) {
            if ((app.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && 
                (app.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0) {
                userApps.add(app);
            }
        }
        
        int totalApps = userApps.size();
        AtomicInteger scannedCount = new AtomicInteger(0);

        ValueAnimator animator = ValueAnimator.ofInt(0, 100);
        animator.setDuration(4000);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        
        animator.addUpdateListener(animation -> {
            if (!isScanning) {
                animation.cancel();
                return;
            }
            int progress = (int) animation.getAnimatedValue();
            scanCircleVisualizer.setProgress(progress);
            txtScanPercent.setText(String.valueOf(progress));
            
            // Dynamic color transition if threats found
            if (hasRisks()) {
                int color = (int) argbEvaluator.evaluate(progress / 100f, blueColor, redColor);
                scanCircleVisualizer.setWaveColor(color);
            }

            int targetCount = (int) (progress / 100.0 * totalApps);
            while (scannedCount.get() < targetCount && scannedCount.get() < totalApps) {
                ApplicationInfo app = userApps.get(scannedCount.get());
                analyzeApp(app.packageName, pm);
                String appName = pm.getApplicationLabel(app).toString();
                
                // Status text animation
                txtScanningStatus.setVisibility(View.VISIBLE);
                txtScanningStatus.setAlpha(0.5f);
                txtScanningStatus.animate().alpha(1f).setDuration(200).start();
                txtScanningStatus.setText("Scanning: " + appName);
                
                int current = scannedCount.incrementAndGet();
                // Update the 'Manual scan' record in real-time
                if (!scanItems.isEmpty() && scanItems.get(0) instanceof MaliciousAppsAdapter.ScanItem.Record) {
                    scanItems.set(0, new MaliciousAppsAdapter.ScanItem.Record("Manual scan", current + " items scanned", "", true));
                    maliciousAppsAdapter.notifyItemChanged(0);
                }
            }
        });
        
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (isScanning) {
                    onScanComplete();
                }
            }
        });
        animator.start();
    }

    private void analyzeApp(String packageName, PackageManager pm) {
        // ML logic here
    }

    private boolean hasRisks() {
        for (MaliciousAppsAdapter.ScanItem item : scanItems) {
            if (item instanceof MaliciousAppsAdapter.ScanItem.Risk) return true;
        }
        return false;
    }

    private void onScanComplete() {
        isScanning = false;
        scanCircleVisualizer.stopScan();
        
        btnScan.setVisibility(View.VISIBLE);
        btnCancel.setVisibility(View.GONE);

        // --- DASHBOARD TRANSITION (Oppo Style) ---
        int finalColor = !hasRisks() ? greenColor : redColor;
        
        // 1. Prepare visual elements for dashboard state
        txtResultTitle.setText(!hasRisks() ? "Secure" : "Risks found");
        txtResultTitle.setTextColor(finalColor);
        txtResultDesc.setText(!hasRisks() ? "Smart Shield is monitoring suspicious activities" : "Found " + getRiskCount() + " threats");
        
        resultCheckIcon.setImageResource(!hasRisks() ? R.drawable.ic_lightning : R.drawable.ic_risk);
        resultCheckIcon.setColorFilter(finalColor);

        // 2. Animate Layout Change
        androidx.constraintlayout.widget.ConstraintSet dashboardSet = new androidx.constraintlayout.widget.ConstraintSet();
        dashboardSet.clone(scanDashboardRoot);
        
        // Shrink and move to Right (Oppo Dashboard state)
        dashboardSet.clear(R.id.scanContainer, androidx.constraintlayout.widget.ConstraintSet.START);
        dashboardSet.connect(R.id.scanContainer, androidx.constraintlayout.widget.ConstraintSet.END, androidx.constraintlayout.widget.ConstraintSet.PARENT_ID, androidx.constraintlayout.widget.ConstraintSet.END);
        
        androidx.transition.Transition transition = new androidx.transition.ChangeBounds();
        transition.setInterpolator(new AccelerateDecelerateInterpolator());
        transition.setDuration(800);
        androidx.transition.TransitionManager.beginDelayedTransition(scanDashboardRoot, transition);
        dashboardSet.applyTo(scanDashboardRoot);

        // 3. Scale and Fade animations
        findViewById(R.id.scanContainer).animate()
            .scaleX(0.7f) // Less aggressive shrink for this header layout
            .scaleY(0.7f)
            .setDuration(800)
            .start();

        percentLayout.animate().alpha(0).setDuration(400).withEndAction(() -> percentLayout.setVisibility(View.INVISIBLE)).start();
        txtScanningStatus.animate().alpha(0).setDuration(400).withEndAction(() -> txtScanningStatus.setVisibility(View.GONE)).start();
        
        resultSummaryLayout.setVisibility(View.VISIBLE);
        resultSummaryLayout.animate().alpha(1.0f).setDuration(800).setStartDelay(200).start();
        resultCheckIcon.animate().alpha(1.0f).setDuration(800).setStartDelay(400).start();

        // 4. Update the records list - Finish active scan item
        if (!scanItems.isEmpty() && scanItems.get(0) instanceof MaliciousAppsAdapter.ScanItem.Record) {
            MaliciousAppsAdapter.ScanItem.Record active = (MaliciousAppsAdapter.ScanItem.Record) scanItems.get(0);
            scanItems.set(0, new MaliciousAppsAdapter.ScanItem.Record(active.getTitle(), active.getSummary(), new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()), false));
            maliciousAppsAdapter.notifyItemChanged(0);
        }
        
        rvMaliciousApps.scheduleLayoutAnimation();
    }

    private int getRiskCount() {
        int count = 0;
        for (MaliciousAppsAdapter.ScanItem item : scanItems) {
            if (item instanceof MaliciousAppsAdapter.ScanItem.Risk) count++;
        }
        return count;
    }
}
