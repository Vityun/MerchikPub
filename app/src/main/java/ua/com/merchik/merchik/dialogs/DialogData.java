package ua.com.merchik.merchik.dialogs;

import static ua.com.merchik.merchik.Globals.HELPDESK_PHONE_NUMBER;
import static ua.com.merchik.merchik.database.room.RoomManager.SQL_DB;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.method.LinkMovementMethod;
import android.text.method.ScrollingMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.StyleSpan;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ExpandableListView;
import android.widget.ExpandableListView.OnChildClickListener;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.widget.AppCompatCheckBox;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import ua.com.merchik.merchik.Activities.DetailedReportActivity.RecycleViewDRAdapterTovar;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.FaceSaveGuard;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.PriceSaveGuard;
import ua.com.merchik.merchik.Activities.DetailedReportActivity.tovarHelpers.PriceDisplay;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.TelephoneMask;
import ua.com.merchik.merchik.Utils.FaceValue;
import ua.com.merchik.merchik.Utils.MySimpleExpandableListAdapter;
import ua.com.merchik.merchik.Utils.Test.ClickableMovementMethod;
import ua.com.merchik.merchik.Utils.UniversalAdapter.AdapterUtil;
import ua.com.merchik.merchik.ViewHolders.Clicks;
import ua.com.merchik.merchik.data.Database.Room.ViewListSDB;
import ua.com.merchik.merchik.data.Lessons.SiteHints.SiteHintsDB;
import ua.com.merchik.merchik.data.Lessons.SiteHints.SiteObjects.SiteObjectsDB;
import ua.com.merchik.merchik.data.PhotoDescriptionText;
import ua.com.merchik.merchik.data.RealmModels.LogDB;
import ua.com.merchik.merchik.data.RealmModels.ReportPrepareDB;
import ua.com.merchik.merchik.data.RealmModels.TovarDB;
import ua.com.merchik.merchik.data.TovarFieldLabels;
import ua.com.merchik.merchik.data.TovarOptions;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.ErrorRealm;
import ua.com.merchik.merchik.dialogs.DialogFilter.DialogFilter;
import ua.com.merchik.merchik.dialogs.features.calendar.MerchikDatePickerLauncher;
import ua.com.merchik.merchik.features.main.video.VideoLessonsLauncher;

public class DialogData {

    public Context context;

    // ---- Data input Dialog ----
    private Map<Integer, String> mapSpinner;
    private Map<Integer, String> mapSpinner2;
    private String textData, textData2;
    public TovarOptions tovarOptions;
    public ReportPrepareDB reportPrepareDB;
    private Supplier<List<ReportPrepareDB>> priceRowsProvider;
    private boolean priceConfirmationPending;

    public void setPriceRowsProvider(Supplier<List<ReportPrepareDB>> provider) {
        priceRowsProvider = provider;
    }

    public void runPriceOperation(String value, Runnable save) {
        if (tovarOptions == null || (tovarOptions.getOptionControlName() != Globals.OptionControlName.PRICE
                && tovarOptions.getOptionControlName() != Globals.OptionControlName.PRICE_BEFORE_PROMOTION)) {
            save.run();
            return;
        }
        if (priceConfirmationPending) return;
        if (value == null || value.isEmpty()) { save.run(); return; }
        List<ReportPrepareDB> rows = priceRowsProvider != null ? priceRowsProvider.get()
                : Collections.singletonList(reportPrepareDB);
        priceConfirmationPending = true;
        dialog.hide();
        PriceSaveGuard.confirmPriceSave(Globals.unwrap(context), rows, value,
                tovarOptions.getOptionControlName() == Globals.OptionControlName.PRICE_BEFORE_PROMOTION,
                () -> { priceConfirmationPending = false; save.run(); },
                () -> {
                    priceConfirmationPending = false;
                    if (!Globals.unwrap(context).isFinishing() && !Globals.unwrap(context).isDestroyed()) {
                        dialog.show();
                        editText.requestFocus();
                        editText.selectAll();
                        editText.post(() -> ((InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE))
                                .showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT));
                    }
                });
    }

    private void submitNumberOperation(DialogClickListener listener) {
        if (tovarOptions != null && tovarOptions.getOptionControlName() == Globals.OptionControlName.FACE) {
            int limit = FaceSaveGuard.inputLimitForRow(reportPrepareDB);
            if (FaceValue.exceedsInputLimit(result, limit)) {
                rejectNumberInput(FaceSaveGuard.inputLimitMessage(limit));
                return;
            }
        }
        if (priceInput) result = PriceDisplay.editorResult(result, originalPriceInput);
        runPriceOperation(result, () -> {
            listener.clicked();
            if (result != null && !result.isEmpty()) dialog.dismiss();
        });
    }


    // ---- Data output Dialog ----
    private String result;
    private boolean priceInput;
    private String originalPriceInput;
    private String result2;
    private int score;

    // ---- UI start ----
    private Dialog dialog;
    private ConstraintLayout layoutDialog, infoLayout, operationLayout, additionalOperationLayout;
    private ConstraintLayout layoutFilter;
    private Drawable drawable;

    private RecyclerView rView, recycler;

    private TextView title, text, textView42, txtLinkOk;
    private TextView additionalText1, additionalText2, additionalText3, additionalText4, additionalText5, additionalText6;
    private TextView additionalTextValue1, additionalTextValue2, additionalTextValue3, additionalTextValue4, additionalTextValue5, additionalTextValue6;

    public ImageView photo, merchikIco;

    private EditText editText, editDate, editText2, editTextSearch;
    private EditText editTextFilter;
    private Spinner spinner, spinner2;
    private ExpandableListView expListView;

    public ImageButton imgBtnClose;
    public ImageButton imgBtnLesson;
    public ImageButton imgBtnVideoLesson;
    public ImageButton imgBtnCall;
    public ImageButton filter;

    public ImageButton imgButtonLighting;

    private Button ok, okRv, okRecycler, cancel, cancel2;
    private Button operationButton1, operationButton2;
    private AppCompatCheckBox bottomCheckbox;
    private Button bottomAction;
    // ---- UI end ----

    private boolean dismissOnlyByButtonsMode = false;
    private boolean passiveDismissEnabled = true;
    private DialogClickListener closeClickListener;
    private Runnable onDismissAction;
    private File imageFile;
    private MerchikDatePickerLauncher datePicker;

    public DialogData() {
    }

    public void setScore(int score) {
        this.score = score;
    }

    public enum Operations {
        Text, TEXT, Telephone, Number, Date, Spinner, DoubleSpinner, EditTextAndSpinner, DecimalNumber,
    }

    public DialogData(Context context) {
        this.context = context;

        dialog = new Dialog(context);
        dialog.setCancelable(true);
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        dialog.setContentView(R.layout.dialog_data);
        dialog.setOnDismissListener(d -> {
            if (!dialog.isShowing()) releaseDialogResources();
            if (onDismissAction != null) onDismissAction.run();
        });
        dialog.getWindow().getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                releaseDialogResources();
            }
        });

        drawable = context.getResources().getDrawable(R.drawable.shape_rounded_corner);

        title = dialog.findViewById(R.id.title);
        text = dialog.findViewById(R.id.text);
        txtLinkOk = dialog.findViewById(R.id.txtLinkOk);

        layoutDialog = dialog.findViewById(R.id.layout_dialog);
        infoLayout = dialog.findViewById(R.id.layout_info);
        operationLayout = dialog.findViewById(R.id.layout_operation);
        additionalOperationLayout = dialog.findViewById(R.id.layout_additional_operation);
        layoutFilter = dialog.findViewById(R.id.layoutFilter);

        rView = dialog.findViewById(R.id.recycler_view);
        recycler = dialog.findViewById(R.id.recycler);

        imgBtnClose = dialog.findViewById(R.id.imageButtonClose);
        imgBtnLesson = dialog.findViewById(R.id.imageButtonLesson);
        imgBtnVideoLesson = dialog.findViewById(R.id.imageButtonVideoLesson);
        imgBtnCall = dialog.findViewById(R.id.imageButtonCall);
        filter = dialog.findViewById(R.id.filter);
        imgButtonLighting = dialog.findViewById(R.id.imageButtonLighting);

        merchikIco = dialog.findViewById(R.id.merchik_ico);

        // ---------- operation block ----------
        editTextSearch = dialog.findViewById(R.id.editTextSearch);
        editText = dialog.findViewById(R.id.editText);
        editTextFilter = dialog.findViewById(R.id.editTextFilter);
        editDate = dialog.findViewById(R.id.editDate);
        spinner = dialog.findViewById(R.id.spinner);
        spinner2 = dialog.findViewById(R.id.spinner2);
        expListView = dialog.findViewById(R.id.expListView);
        editText2 = dialog.findViewById(R.id.editText2);

        // operation buttons
        operationButton1 = dialog.findViewById(R.id.operationButton1);
        operationButton2 = dialog.findViewById(R.id.operationButton2);

        // ---------- buttons ----------
        ok = dialog.findViewById(R.id.ok);
        okRv = dialog.findViewById(R.id.okRv);
        okRecycler = dialog.findViewById(R.id.okRecycler);
        cancel = dialog.findViewById(R.id.cancel);
        cancel2 = dialog.findViewById(R.id.cancel2);

        textView42 = dialog.findViewById(R.id.textView42);

        closeClickListener = () -> dialog.dismiss();
        applyDismissMode();

    }

    public boolean isDialogShow() {
        return dialog.isShowing();
    }

    public void setDismissOnOutsideTouch(boolean enabled) {
        dialog.setCanceledOnTouchOutside(enabled);
    }

    public void setPassiveDismissEnabled(boolean enabled) {
        passiveDismissEnabled = enabled;
        applyDismissMode();
    }

    public TextView getMessageView() {
        return text;
    }

    public interface DialogClickListener {
        void clicked();
    }

    public void show() {
        if (dialog != null && !dialog.isShowing()) {
            dialog.show();
            DialogManager.register(this);
            loadPreviewImage();
        }
    }

    public void dismiss() {
        if (dialog != null) {
            dialog.dismiss();
            releaseDialogResources();
        }
    }

    private void releaseDialogResources() {
        DialogManager.unregister(this);
        if (datePicker != null) {
            datePicker.dismiss();
            datePicker = null;
        }
        if (photo != null) {
            Glide.with(context.getApplicationContext()).clear(photo);
            photo.setImageDrawable(null);
        }
    }

    //---------------
    public void setTitle(String title) {
        this.title.setVisibility(View.VISIBLE);
        if (title != null && !title.equals("")) {
            this.title.setText(title);
        } else {
            this.title.setVisibility(View.GONE);
        }
    }

    public void setTitle(StringBuilder title) {
        this.title.setVisibility(View.VISIBLE);
        if (title != null) {
            this.title.setText(title);
        } else {
            this.title.setVisibility(View.GONE);
        }
    }

    public void setTitle(CharSequence title) {
        this.title.setVisibility(View.VISIBLE);
        if (title != null) {
            this.title.setText(title);
        } else {
            this.title.setVisibility(View.GONE);
        }
    }


    public void setText(CharSequence text) {
        this.text.setVisibility(View.VISIBLE);
        // Pika
        this.text.setMovementMethod(LinkMovementMethod.getInstance());
        if (text != null && !text.equals("")) {
            this.text.setText(text);
        } else {
            this.text.setVisibility(View.GONE);
        }
    }

    public void setTextScroll() {
        if (text != null && !text.equals("")) {
            text.setMovementMethod(new ScrollingMovementMethod());
            text.setVerticalScrollBarEnabled(true);
            text.setScrollbarFadingEnabled(false);
        }
    }

    public void setEditTextSearch(RecycleViewDRAdapterTovar adapter) {
        this.editTextSearch.setVisibility(View.VISIBLE);
        this.editTextSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (s.length() != 0) {
                    adapter.getFilter().filter(s);
                }
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });
    }

    public String getEditTextSearchText() {
        String res = "";
        if (this.editTextSearch != null) {
            res = this.editTextSearch.getText().toString();
        }
        return res;
    }

    public void setTextTest(SpannableStringBuilder text) {
        this.text.setVisibility(View.VISIBLE);
        if (text != null && !text.equals("")) {
            this.text.setText(text);
        } else {
            this.text.setVisibility(View.GONE);
        }
    }

//    public void setText(SpannableStringBuilder text) {
//        this.text.setVisibility(View.VISIBLE);
//        this.text.setLinksClickable(false);
//        this.text.setMaxLines(5);
//        if (text != null && !text.equals("")) {
//            this.text.setText(text);
//        } else {
//            this.text.setVisibility(View.GONE);
//        }
//    }

    //
    public void setText(SpannableStringBuilder text, DialogClickListener clickListener) {
        this.text.setVisibility(View.VISIBLE);
        this.text.setScrollbarFadingEnabled(false);
        this.text.setMovementMethod(ClickableMovementMethod.getInstance());// Делаю возможность скролить текст
        this.text.setClickable(false);
        this.text.setLongClickable(false);

        if (text != null && !text.equals("")) {
            this.text.setText(text);
            this.text.setOnClickListener(v -> clickListener.clicked());
        } else {
            this.text.setVisibility(View.GONE);
        }
    }

    //
//    public void setTextOneClick(SpannableStringBuilder text, DialogClickListener clickListener) {
//        this.text.setVisibility(View.VISIBLE);
//        this.text.setScrollbarFadingEnabled(false);

    ////        this.text.setMovementMethod(ClickableMovementMethod.getInstance());// Делаю возможность скролить текст
//        this.text.setMovementMethod(LinkMovementMethod.getInstance());// Делаю возможность скролить текст
//        this.text.setClickable(false);
//        this.text.setLongClickable(false);
//
//        if (text != null && !text.equals("")) {
//            this.text.setText(text);
//            this.text.setOnClickListener(v -> clickListener.clicked());
//        } else {
//            this.text.setVisibility(View.GONE);
//        }
//    }
    public void setClose(DialogClickListener clickListener) {
        closeClickListener = clickListener;
        applyDismissMode();
    }

    public void setBottomCheckbox(String label, boolean checked,
                                  CompoundButton.OnCheckedChangeListener listener) {
        if (bottomCheckbox == null) {
            float density = context.getResources().getDisplayMetrics().density;
            bottomCheckbox = new AppCompatCheckBox(context);
            bottomCheckbox.setId(View.generateViewId());
            bottomCheckbox.setTextSize(14);
            bottomCheckbox.setTextColor(Color.BLACK);
            bottomCheckbox.setMinHeight(Math.round(48 * density));

            ConstraintLayout.LayoutParams params = new ConstraintLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID;
            params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
            params.topToBottom = text.getId();
            params.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            params.setMarginStart(Math.round(16 * density));
            params.setMarginEnd(Math.round(16 * density));
            params.topMargin = Math.round(8 * density);
            params.bottomMargin = Math.round(16 * density);
            layoutDialog.addView(bottomCheckbox, params);

            ConstraintLayout.LayoutParams textParams = (ConstraintLayout.LayoutParams) text.getLayoutParams();
            textParams.bottomToBottom = ConstraintLayout.LayoutParams.UNSET;
            textParams.bottomToTop = bottomCheckbox.getId();
            textParams.bottomMargin = 0;
            text.setLayoutParams(textParams);
        }
        bottomCheckbox.setOnCheckedChangeListener(null);
        bottomCheckbox.setText(label);
        bottomCheckbox.setChecked(checked);
        bottomCheckbox.setOnCheckedChangeListener(listener);
    }

    public void setBottomActionNotClose(CharSequence label, DialogClickListener listener) {
        if (bottomAction == null) {
            float density = context.getResources().getDisplayMetrics().density;
            bottomAction = new Button(context);
            bottomAction.setId(View.generateViewId());
            bottomAction.setTextSize(14);
            bottomAction.setAllCaps(false);
            bottomAction.setMinHeight(Math.round(48 * density));
            bottomAction.setPadding(Math.round(20 * density), bottomAction.getPaddingTop(),
                    Math.round(20 * density), bottomAction.getPaddingBottom());

            View anchor = cancel2.getVisibility() == View.VISIBLE ? cancel2
                    : ok.getVisibility() == View.VISIBLE ? ok : text;
            ConstraintLayout.LayoutParams params = new ConstraintLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.constrainedWidth = true;
            params.startToStart = ConstraintLayout.LayoutParams.PARENT_ID;
            params.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
            params.horizontalBias = 1;
            params.topToBottom = anchor.getId();
            params.bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID;
            params.setMarginStart(Math.round(16 * density));
            params.setMarginEnd(Math.round(16 * density));
            params.topMargin = Math.round(8 * density);
            params.bottomMargin = Math.round(16 * density);
            layoutDialog.addView(bottomAction, params);

            ConstraintLayout.LayoutParams anchorParams = (ConstraintLayout.LayoutParams) anchor.getLayoutParams();
            anchorParams.bottomToBottom = ConstraintLayout.LayoutParams.UNSET;
            anchorParams.bottomToTop = bottomAction.getId();
            if (anchor == cancel2) {
                anchorParams.topToBottom = ok.getVisibility() == View.VISIBLE ? ok.getId() : text.getId();
            }
            anchorParams.bottomMargin = 0;
            anchor.setLayoutParams(anchorParams);
        }
        bottomAction.setText(label);
        bottomAction.setOnClickListener(v -> listener.clicked());
    }

    public void setDismissOnlyByButtonsMode(boolean enabled) {
        dismissOnlyByButtonsMode = enabled;
        applyDismissMode();
    }

    public void setOnDismissAction(Runnable action) {
        onDismissAction = action;
    }

    private void applyDismissMode() {
        if (dialog == null || imgBtnClose == null) return;

        boolean allowPassiveDismiss = passiveDismissEnabled && !dismissOnlyByButtonsMode;
        dialog.setCancelable(allowPassiveDismiss);
        dialog.setCanceledOnTouchOutside(allowPassiveDismiss);

        if (dismissOnlyByButtonsMode) {
            imgBtnClose.setVisibility(View.GONE);
            imgBtnClose.setOnClickListener(null);
        } else {
            imgBtnClose.setVisibility(View.VISIBLE);
            imgBtnClose.setOnClickListener(v -> {
                if (closeClickListener != null) {
                    closeClickListener.clicked();
                } else {
                    dialog.dismiss();
                }
            });
        }
    }

    public void setLessonAction(DialogClickListener listener) {
        imgBtnLesson.setVisibility(View.VISIBLE);
        imgBtnLesson.setContentDescription(imgBtnLesson.getResources().getString(R.string.object_890));
        imgBtnLesson.setOnClickListener(v -> listener.clicked());
    }

    public void setLesson(Context context, boolean visualise, int objectId) {
        if (visualise) imgBtnLesson.setVisibility(View.VISIBLE);
        SiteObjectsDB data = RealmManager.getLesson(objectId);

        imgBtnLesson.setOnClickListener(v -> {
            if (data != null) {
                DialogData dialogLesson = new DialogData(context);
                dialogLesson.setTitle("Підказка");
                dialogLesson.setText(data.getComments());
                dialogLesson.show();
            } else {
                Toast.makeText(context, "Для этой странички урок ещё не создан.", Toast.LENGTH_LONG).show();
            }
        });

        imgBtnLesson.setOnLongClickListener(v -> {
            if (data != null) {
                Toast.makeText(context, data.getNm(), Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(context, "Для этой странички урок ещё не создан.", Toast.LENGTH_LONG).show();
            }
            return true;
        });
    }

    public void setVideoLesson(Context context, boolean visualise, int objectId, DialogClickListener clickListener, Clicks.clickVoid click) {
        Log.e("setVideoLesson", "click0 Oid: " + objectId);
        try {
            if (visualise) {
                imgBtnVideoLesson.setVisibility(View.VISIBLE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    imgBtnVideoLesson.getBackground().setTint(Color.RED);
                } else {
                    imgBtnVideoLesson.setBackgroundColor(Color.RED);
                }
                imgBtnVideoLesson.setColorFilter(Color.WHITE);
            }

            SiteObjectsDB object = RealmManager.getLesson(objectId);
            Log.e("setVideoLesson", "object: " + object.getID());

            SiteHintsDB data = null;
            try {
                if (object.getLessonId() != null) {
                    data = RealmManager.getVideoLesson(Integer.parseInt(object.getLessonId()));
                } else {
                    Log.e("setVideoLesson", "getLessonId=null");
                }
            } catch (Exception e) {
                Log.e("setVideoLesson", "Exception e: " + e);
            }


            SiteHintsDB finalData = data;
            imgBtnVideoLesson.setOnClickListener(v -> {
                Log.e("setVideoLesson", "click");
                if (finalData != null) {
                    long obj = finalData.getID();
                    RealmManager.setRowToLog(Collections.singletonList(
                            new LogDB(
                                    RealmManager.getLastIdLogDB() + 1,
                                    System.currentTimeMillis() / 1000,
                                    "Факт перегляду відео-урока. " + finalData.getTitle(),
                                    1261,
                                    null,
                                    null,
                                    obj,
                                    null,
                                    null,
                                    Globals.session,
                                    null,
                                    null,
                                    null)));

                    try {
                        // Записываю в ЛОГ инфу о том что видео просмотрено.
                        ViewListSDB viewListSDB = new ViewListSDB();
                        viewListSDB.lessonId = finalData.getID();
                        viewListSDB.merchikId = Globals.userId;
                        viewListSDB.dt = System.currentTimeMillis() / 1000;
                        SQL_DB.videoViewDao().insertAll(Collections.singletonList(viewListSDB));
                        Globals.writeToMLOG("ERROR", "DialogData/setVideoLesson/videoViewDao().insertAll", "Успешно посмотрел ролик: " + finalData.getID());
                        click.click();
                    } catch (Exception e) {
                        Globals.writeToMLOG("ERROR", "DialogData/setVideoLesson/videoViewDao().insertAll", "Exception e: " + e);
                    }


                    Log.e("setVideoLesson", "click1");
                    if (clickListener == null) {

                        String s = finalData.getUrl();
                        Log.e("setVideoLesson", "click2.URL: " + s);
                        s = s.replace("http://www.youtube.com/", "http://www.youtube.com/embed/");
                        Log.e("setVideoLesson", "click2.replace.URL: " + s);
                        s = s.replace("watch?v=", "");
                        Log.e("setVideoLesson", "click2.replace.URL: " + s);

                        // Отображаем видео
                        DialogVideo video = new DialogVideo(context);
//                    video.setMerchikIco();
                        video.setTitle("" + finalData.getNm());
                        video.setClose(() -> {
                            Log.e("DialogVideo", "click X");
                            video.dismiss();
                        });
                        video.setVideoLesson(context, true, 0, () -> {
                            Log.e("DialogVideo", "click Video");
                            context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(finalData.getUrl())));
                        }, null);
                        video.setVideo("<html><body><iframe width=\"700\" height=\"600\" src=\"" + s + "\"></iframe></body></html>");

                        video.show();

                    } else {
                        Log.e("setVideoLesson", "click3");
                        // Переходим по ссылке
                        context.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(finalData.getUrl()))); // Запускаем стартовый ролик - презентацию
                        clickListener.clicked();
                    }
                } else {
                    Log.e("setVideoLesson", "click4");
                    Toast.makeText(context, "Для этой странички Видеоурок ещё не создан.", Toast.LENGTH_LONG).show();
                }


            });


            imgBtnVideoLesson.setOnLongClickListener(v -> {
                if (finalData != null) {
                    Toast.makeText(context, finalData.getNm(), Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(context, "Для этой странички Видеоурок ещё не создан.", Toast.LENGTH_LONG).show();
                }
                return true;
            });
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "DialogData/setVideoLesson", "Exception e: " + e);
        }
    }

    public void setVideoLesson(Context context, boolean visualise, Integer[] objectIds, DialogClickListener clickListener, Clicks.clickVoid click) {
        try {
            if (visualise) {
                imgBtnVideoLesson.setVisibility(View.VISIBLE);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    imgBtnVideoLesson.getBackground().setTint(Color.RED);
                } else {
                    imgBtnVideoLesson.setBackgroundColor(Color.RED);
                }
                imgBtnVideoLesson.setColorFilter(Color.WHITE);
            }

            List<SiteObjectsDB> siteObjects = RealmManager.getLesson(objectIds);

            List<SiteHintsDB> data = null;
            try {
                if (siteObjects != null) {
                    Integer[] siteObjectIds = new Integer[siteObjects.size()];
                    for (int i = 0; i < siteObjects.size(); i++) {
                        int lessId = Integer.parseInt(siteObjects.get(i).getLessonId());
                        if (lessId != 0) siteObjectIds[i] = lessId;
                    }
                    data = RealmManager.getVideoLesson(siteObjectIds);
                    if (data != null) Collections.reverse(data);
                }
            } catch (Exception e) {
                Log.e("setVideoLesson", "Exception e: " + e);
            }

            List<SiteHintsDB> finalData = data;
            imgBtnVideoLesson.setOnClickListener(v -> {
                if (finalData != null) {
                    Log.e("setVideoLesson", "click1");
                    if (clickListener == null) {
                        VideoLessonsLauncher.openByObjectIds(context, objectIds);
                    }
                } else {
                    Log.e("setVideoLesson", "click4");
                    Toast.makeText(context, "Для этой странички Видеоурок ещё не создан.", Toast.LENGTH_LONG).show();
                }


            });
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "DialogData/setVideoLesson", "Exception e: " + e);
        }
    }

    public void setVideoLessonById(Context context, int lessonId) {
        imgBtnVideoLesson.setVisibility(View.VISIBLE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            imgBtnVideoLesson.getBackground().setTint(Color.RED);
        } else {
            imgBtnVideoLesson.setBackgroundColor(Color.RED);
        }
        imgBtnVideoLesson.setColorFilter(Color.WHITE);
        imgBtnVideoLesson.setOnClickListener(v -> {
            if (RealmManager.getVideoLesson(lessonId) == null) {
                Toast.makeText(context, "Відеоурок ще не завантажено. Виконайте обмін даними.", Toast.LENGTH_LONG).show();
                return;
            }
            VideoLessonsLauncher.openByLessonIds(context, Collections.singletonList(lessonId));
        });
    }

    public void setImgBtnCall(Context context) {

        Log.e("setImgBtnCall", "i`m here");

        imgBtnCall.setVisibility(View.VISIBLE);
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            imgBtnCall.getBackground().setTint(context.getResources().getColor(R.color.greenCol));
//        } else {
//            imgBtnCall.setBackgroundColor(Color.GREEN);
//        }
        imgBtnCall.setColorFilter(Color.DKGRAY);
        imgBtnCall.setOnClickListener((v -> {
            Globals.telephoneCall(context, HELPDESK_PHONE_NUMBER);
        }));

        Log.e("setImgBtnCall", "and here");
    }


    public void setMerchikIco(Context context) {
        merchikIco.setVisibility(View.VISIBLE);
        Drawable drawable = merchikIco.getBackground();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            drawable.setTint(context.getResources().getColor(R.color.colotSelectedTab));
        }
    }

    public void setDialogIco() {
        merchikIco.setVisibility(View.VISIBLE);
        merchikIco.setImageDrawable(dialog.getContext().getResources().getDrawable(R.drawable.ic_caution));
//        Drawable drawable = merchikIco.getBackground();
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            drawable.setTint(dialog.getContext().getResources().getColor(R.color.colotSelectedTab));
//        }
    }

    public void setDialogNormalIco() {
        merchikIco.setVisibility(View.VISIBLE);
        merchikIco.setImageDrawable(dialog.getContext().getResources().getDrawable(R.drawable.ic_normal));
//        Drawable drawable = merchikIco.getBackground();
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            drawable.setTint(dialog.getContext().getResources().getColor(R.color.colotSelectedTab));
//        }
    }

    public void setProductImage(TovarDB product, File preview) {
        photo = dialog.findViewById(R.id.img);
        infoLayout.setVisibility(View.VISIBLE);
        photo.setVisibility(View.VISIBLE);
        imageFile = preview;
        photo.setOnClickListener(v -> TovarPhotoDialogLauncher.show(Globals.unwrap(context), product));
        if (dialog.isShowing()) loadPreviewImage();
    }

    private void loadPreviewImage() {
        if (photo == null) return;
        int size = Math.max(1, Math.round(100 * context.getResources().getDisplayMetrics().density));
        Glide.with(context.getApplicationContext())
                .load(imageFile)
                .override(size, size)
                .fitCenter()
                .placeholder(R.drawable.brand_wordmark)
                .error(R.drawable.brand_wordmark)
                .into(photo);
    }

    public void setAdditionalBarcodeCopy(String barcode) {
        BarcodeCopyLink.apply(additionalTextValue3, barcode);
    }

    public void setAdditionalInfoFooter(String label, String value, DialogClickListener onValueClick) {
        TextView footer = dialog.findViewById(R.id.additionalInfoFooter);
        SpannableStringBuilder field = new SpannableStringBuilder(label);
        field.setSpan(new StyleSpan(Typeface.BOLD), 0, field.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        field.append(" ");
        int start = field.length();
        field.append(value);
        if (onValueClick != null) {
            field.setSpan(new ClickableSpan() {
                @Override public void onClick(View widget) { onValueClick.clicked(); }
            }, start, field.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        footer.setMovementMethod(onValueClick == null ? null : LinkMovementMethod.getInstance());
        footer.setText(field);
        footer.setVisibility(View.VISIBLE);
    }

    public void setBarcodeCopy(String barcode) {
        BarcodeCopyLink.apply(text, barcode);
    }

    public void setAdditionalText(PhotoDescriptionText data) {
        additionalText1 = dialog.findViewById(R.id.additionalText1);
        additionalText2 = dialog.findViewById(R.id.additionalText2);
        additionalText3 = dialog.findViewById(R.id.additionalText3);
        additionalText4 = dialog.findViewById(R.id.additionalText4);
        additionalText5 = dialog.findViewById(R.id.additionalText5);
        additionalText6 = dialog.findViewById(R.id.additionalText6);

        additionalTextValue1 = dialog.findViewById(R.id.additionalTextValue1);
        additionalTextValue2 = dialog.findViewById(R.id.additionalTextValue2);
        additionalTextValue3 = dialog.findViewById(R.id.additionalTextValue3);
        additionalTextValue4 = dialog.findViewById(R.id.additionalTextValue4);
        additionalTextValue5 = dialog.findViewById(R.id.additionalTextValue5);
        additionalTextValue6 = dialog.findViewById(R.id.additionalTextValue6);


//        Map<String, String> map = new HashMap<>();
//
//        map.put("Data", new Date().toString());
//        map.put("Location", new Date().toString());
//        map.put("Data", new Date().toString());
//        map.put("Data", new Date().toString());

        // 1
        if (checkString(data.row1Text)) {
            additionalText1.setVisibility(View.VISIBLE);
            additionalText1.setText(data.row1Text);
        }

        if (data.row1TextValue != null && !data.row1TextValue.trim().isEmpty()) {
            additionalTextValue1.setVisibility(View.VISIBLE);
            additionalTextValue1.setText(data.row1TextValue);
        } else {
            additionalTextValue1.setVisibility(View.GONE);
            if (checkString(data.row1Text)) {
                ConstraintLayout.LayoutParams headerParams =
                        (ConstraintLayout.LayoutParams) additionalText1.getLayoutParams();
                headerParams.width = 0;
                headerParams.endToEnd = ConstraintLayout.LayoutParams.PARENT_ID;
                headerParams.endToStart = ConstraintLayout.LayoutParams.UNSET;
                additionalText1.setLayoutParams(headerParams);
            }
        }

        // 2
        if (checkString(data.row2Text)) {
            additionalText2.setVisibility(View.VISIBLE);
            additionalText2.setText(data.row2Text);
        }

        if (checkString(data.row2TextValue)) {
            additionalTextValue2.setVisibility(View.VISIBLE);
            additionalTextValue2.setText(data.row2TextValue);
        }

        // 3
        if (checkString(data.row3Text)) {
            additionalText3.setVisibility(View.VISIBLE);
            additionalText3.setText(data.row3Text);
        }

        if (checkString(data.row3TextValue)) {
            additionalTextValue3.setVisibility(View.VISIBLE);
            additionalTextValue3.setText(data.row3TextValue);
        }

        // 4
        if (checkString(data.row4Text)) {
            additionalText4.setVisibility(View.VISIBLE);
            additionalText4.setText(data.row4Text);
        }

        if (checkString(data.row4TextValue)) {
            additionalTextValue4.setVisibility(View.VISIBLE);
            additionalTextValue4.setText(data.row4TextValue);
        }

        // 5
        if (checkString(data.row5Text)) {
            additionalText5.setVisibility(View.VISIBLE);
            additionalText5.setText(data.row5Text);
        }

        if (checkString(data.row5TextValue)) {
            additionalTextValue5.setVisibility(View.VISIBLE);
            additionalTextValue5.setText(data.row5TextValue);
        }

        // 6
        if (checkString(data.row6Text)) {
            additionalText6.setVisibility(View.VISIBLE);
            additionalText6.setText(data.row6Text);
        }

        if (checkString(data.row6TextValue)) {
            additionalTextValue6.setVisibility(View.VISIBLE);
            additionalTextValue6.setText(data.row6TextValue);
        }
    }


    public void setEditTextHint(String hint) {
        if (editText != null) {
            editText.setHint(hint);
        }
    }

    public void setEditTextText(String text) {
        if (editText != null) {
            editText.setText(text);
        }
    }

    private void submitWithKeyboard() {
        editText.setImeOptions(EditorInfo.IME_ACTION_DONE);
        editText.setOnEditorActionListener((v, actionId, event) -> handleEditorSubmit(
                actionId, event == null ? KeyEvent.KEYCODE_UNKNOWN : event.getKeyCode(),
                event == null ? -1 : event.getAction(), event != null && event.isCanceled(),
                ok.isShown() && ok.isEnabled(), ok::performClick));
    }

    static boolean handleEditorSubmit(int actionId, int keyCode, int keyAction, boolean canceled,
                                      boolean buttonAvailable, Runnable click) {
        if (keyAction == -1) {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
        } else {
            if (keyCode != KeyEvent.KEYCODE_ENTER && keyCode != KeyEvent.KEYCODE_NUMPAD_ENTER) return false;
            // Consume both halves of Enter but submit only once, on release.
            if (keyAction != KeyEvent.ACTION_UP || canceled) return true;
        }
        if (buttonAvailable) click.run();
        return true;
    }

    /*27.03.2022
     * Использование базового EditText как поля для внесения телефона
     * */
    public void setTelephoneEditText(String data, Clicks.clickText click) {
        operationLayout.setVisibility(View.VISIBLE);
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);

        editText.setVisibility(View.VISIBLE);
        if (data != null && !data.equals(""))
            editText.setText(data);   // Если поле для заполениня не пустое - заполняем значением
        editText.setSelection(editText.getText().length());

        editText.setSelectAllOnFocus(true);
        editText.selectAll();

        submitWithKeyboard();
        editText.setRawInputType(InputType.TYPE_CLASS_PHONE);

        editText.addTextChangedListener(new TelephoneMask());

        ok.setVisibility(View.VISIBLE);
        ok.setText("Зарегистрироваться");
        ok.setOnClickListener(click == null ? null : v -> click.click(editText.getText().toString()));
    }

    /**
     * 11.01.2021
     * Установка операции.
     * <p>
     * 1 - EditText текст
     * 2 - EditText число
     * 3 - EditText дата
     * 4 - Spinner выбор
     */
    public void setOperation(Operations operation, String data, Map<Integer, String> map, DialogClickListener listener) {
        priceInput = (operation == Operations.Number || operation == Operations.DecimalNumber)
                && tovarOptions != null
                && (tovarOptions.getOptionControlName() == Globals.OptionControlName.PRICE
                || tovarOptions.getOptionControlName() == Globals.OptionControlName.PRICE_BEFORE_PROMOTION);
        originalPriceInput = priceInput ? data : null;
        operationLayout.setVisibility(View.VISIBLE);
        ok.setVisibility(View.VISIBLE);
        ok.setText(tovarOptions != null ? "Зберегти" : "Сохранить");

        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);

        switch (operation) {
            case TEXT:
                ok.setVisibility(View.GONE);
                editText.setOnEditorActionListener(null);
                editText.setVisibility(View.VISIBLE);
                if (data.equals("Введіть значення")) {
                    editText.setHint(data);
                } else if (data.contains("Зауважень")) {
                    editText.setHint(data);
                    result = data;
                } else if (data.contains("Ваш")) {
                    editText.setHint(data);
                } else {
                    editText.setText(data);
                }

                editText.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {

                    }

                    @Override
                    public void onTextChanged(CharSequence charSequence, int i, int i1, int i2) {

                    }

                    @Override
                    public void afterTextChanged(Editable editable) {
                        result = editable.toString();
                    }
                });
                break;
            case Text:
                editText.setVisibility(View.VISIBLE);
                editText.setText(data);
                editText.setSelection(editText.getText().length()); // Устанавливаем курсор

                editText.setSelectAllOnFocus(true);
                editText.selectAll();

                submitWithKeyboard();
                ok.setOnClickListener(v -> {
                    result = editText.getText().toString();
                    Log.e("setOperation", "Text.result: " + result);

                    listener.clicked();
                    if (result != null && !result.equals("")) {
                        dialog.dismiss();
                    }
                });
                break;

            case DecimalNumber:
                editText.setVisibility(View.VISIBLE);
                editText.setGravity(Gravity.CENTER);
                editText.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);

                if (data != null && data.equals("Введіть значення")) {
                    editText.setHint(data);
                } else {
                    String prepared = priceInput ? PriceDisplay.format(data) : normalizeDecimalInput(data);
                    editText.setText(prepared);
                }

                editText.setSelection(editText.getText().length());

                editText.setSelectAllOnFocus(true);
                editText.selectAll();

                editText.setSingleLine(true);
                submitWithKeyboard();

                editText.setRawInputType(
                        InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                );

                editText.setKeyListener(
                        android.text.method.DigitsKeyListener.getInstance("0123456789.,")
                );

                final boolean[] selfChange = {false};

                editText.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    }

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                    }

                    @Override
                    public void afterTextChanged(Editable editable) {
                        if (selfChange[0]) return;

                        String source = editable.toString();
                        String fixed = normalizeDecimalInput(source);

                        if (!source.equals(fixed)) {
                            selfChange[0] = true;
                            editText.setText(fixed);
                            editText.setSelection(editText.getText().length());
                            selfChange[0] = false;
                        }

                        result = fixed;
                    }
                });

                ok.setOnClickListener(v -> {
                    result = normalizeDecimalResult(editText.getText().toString());

                    Log.e("setOperation", "DecimalNumber.result: " + result);

                    if (isValidDecimalResult(result)) {
                        submitNumberOperation(listener);
                    } else {
                        Toast.makeText(
                                dialog.getContext(),
                                "Внесіть коректне число",
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });

                break;

            case Telephone:
                editText.setVisibility(View.VISIBLE);
                editText.setText(data);
                editText.setSelection(editText.getText().length());

                editText.setSelectAllOnFocus(true);
                editText.selectAll();

                submitWithKeyboard();
                editText.setRawInputType(InputType.TYPE_CLASS_PHONE);

                editText.addTextChangedListener(new TelephoneMask());

                ok.setOnClickListener(v -> {
                    result = editText.getText().toString();
                    listener.clicked();
                    dialog.dismiss();
                });

                break;

            case Number:
                editText.setVisibility(View.VISIBLE);
                if ("Введіть значення".equals(data)) {
                    editText.setHint(data);
                } else
                    editText.setText(priceInput ? PriceDisplay.format(data) : data);
                editText.setSelection(editText.getText().length());

                editText.setSelectAllOnFocus(true);
                editText.selectAll();

                submitWithKeyboard();
                editText.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                ok.setOnClickListener(v -> {
                    result = editText.getText().toString();
                    Log.e("setOperation", "Number.result: " + result);

                    submitNumberOperation(listener);
                });
                break;

            case Date:
                editDate.setVisibility(View.VISIBLE);
                result = MerchikDatePickerLauncher.toStorageDate(data);
                editDate.setHint(tovarOptions != null ? TovarFieldLabels.DATE_HINT : "ДД.ММ.ГГГГ");
                editDate.setText(MerchikDatePickerLauncher.formatForDisplay(result));
                dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
                editDate.setOnClickListener(v -> {
                    if (datePicker == null) datePicker = new MerchikDatePickerLauncher(context);
                    String calendarTitle = tovarOptions != null
                            ? tovarOptions.getOptionLong() : title.getText().toString();
                    datePicker.show(result, calendarTitle, value -> {
                        result = value;
                        editDate.setText(MerchikDatePickerLauncher.formatForDisplay(value));
                    });
                });

                // The caller validates the date before closing this dialog.
                ok.setOnClickListener(v -> listener.clicked());
                break;

            case Spinner:
                spinner.setVisibility(View.VISIBLE);

                Log.e("setOperation", "map: " + map);

                if (map != null) {
                    String[] res = map.values().toArray(new String[0]);
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(dialog.getContext(), android.R.layout.simple_spinner_item, res);
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_item);
                    spinner.setAdapter(adapter);

                    SpinnerDialogData spinnerDialogData = new SpinnerDialogData();
                    spinnerDialogData.setData(map);
                    Log.e("setOperation", "map: " + map);
                    spinner.setOnItemSelectedListener(spinnerDialogData);

                    ok.setOnClickListener(v -> {
                        result = spinner.getSelectedItem().toString();
                        Log.e("setOperation", "Spinner.result: " + result);
                        listener.clicked();
                        dialog.dismiss();
                    });
                }
                break;


            case DoubleSpinner:
                spinner.setVisibility(View.VISIBLE);
                spinner2.setVisibility(View.VISIBLE);

                if (mapSpinner != null && mapSpinner.size() > 0) {
                    String[] res = mapSpinner.values().toArray(new String[0]);

                    ArrayAdapter<String> adapter = new ArrayAdapter(dialog.getContext(), android.R.layout.simple_spinner_item, res) {
                        @Override
                        public boolean isEnabled(int position) {
                            if (position == 0) {
                                return false;
                            } else {
                                return true;
                            }
                        }

                        @Override
                        public View getDropDownView(int position, View convertView,
                                                    ViewGroup parent) {
                            View view = super.getDropDownView(position, convertView, parent);
                            TextView tv = (TextView) view;
                            if (position == 0) {
                                // Set the hint text color gray
                                tv.setTextColor(Color.GRAY);
                            } else {
                                tv.setTextColor(Color.BLACK);
                            }
                            return view;
                        }
                    };
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_item);
                    spinner.setAdapter(adapter);

                    if (textData != null && !textData.equals("") && !textData.equals("0")) {
                        int spinnerPosition = adapter.getPosition(textData);
                        spinner.setSelection(spinnerPosition);
                    }

                    SpinnerDialogData spinnerDialogData = new SpinnerDialogData() {
                        public void onItemSelected(AdapterView<?> parent,
                                                   View view, int pos, long id) {
                            try {
                                String s = parent.getSelectedItem().toString();
                                result = Globals.getKeyForValueS(s, mapSpinner);
                            } catch (Exception e) {
                            }
                        }
                    };
                    spinnerDialogData.setData(mapSpinner);
                    Log.e("setOperation", "map: " + mapSpinner);
                    spinner.setOnItemSelectedListener(spinnerDialogData);
                }

                if (mapSpinner2 != null && mapSpinner2.size() > 0) {
                    String[] res = mapSpinner2.values().toArray(new String[0]);

                    ArrayAdapter<String> adapter = new ArrayAdapter(dialog.getContext(), android.R.layout.simple_spinner_item, res) {
                        @Override
                        public boolean isEnabled(int position) {
                            if (position == 0) {
                                return false;
                            } else {
                                return true;
                            }
                        }

                        @Override
                        public View getDropDownView(int position, View convertView,
                                                    ViewGroup parent) {
                            View view = super.getDropDownView(position, convertView, parent);
                            TextView tv = (TextView) view;
                            if (position == 0) {
                                // Set the hint text color gray
                                tv.setTextColor(Color.GRAY);
                            } else {
                                tv.setTextColor(Color.BLACK);
                            }
                            return view;
                        }
                    };
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_item);
                    spinner2.setAdapter(adapter);

                    if (textData2 != null && !textData2.equals("") && !textData2.equals("0")) {
                        int spinnerPosition = adapter.getPosition(textData2);
                        spinner2.setSelection(spinnerPosition);
                    }

                    SpinnerDialogData spinnerDialogData = new SpinnerDialogData() {
                        public void onItemSelected(AdapterView<?> parent,
                                                   View view, int pos, long id) {
                            try {
                                String s = parent.getSelectedItem().toString();
                                result2 = Globals.getKeyForValueS(s, mapSpinner2);
                            } catch (Exception e) {
                            }
                        }
                    };
                    spinnerDialogData.setData(mapSpinner2);
                    Log.e("setOperation", "map: " + mapSpinner2);
                    spinner2.setOnItemSelectedListener(spinnerDialogData);
                }


                ok.setOnClickListener(v -> {
                    result = Globals.getKeyForValueS(spinner.getSelectedItem().toString(), mapSpinner);
                    result2 = Globals.getKeyForValueS(spinner2.getSelectedItem().toString(), mapSpinner2);

                    if (result.equals("") || result.equals("0") || result2.equals("") || result2.equals("0")) {
                        Toast.makeText(dialog.getContext(), "Для збереження потрібно внести ОБИДВА реквізити! \nСпробуйте ще раз.", Toast.LENGTH_LONG).show();
                    } else {
                        listener.clicked();
                        dialog.dismiss();
                    }
                });

                break;


            case EditTextAndSpinner:
                spinner.setVisibility(View.VISIBLE);
                editText2.setVisibility(View.VISIBLE);


                try {
                    Field popup = Spinner.class.getDeclaredField("mPopup");
                    popup.setAccessible(true);

                    // Get private mPopup member variable and try cast to ListPopupWindow
                    android.widget.ListPopupWindow popupWindow = (android.widget.ListPopupWindow) popup.get(spinner);

                    // Set popupWindow height to 500px
                    popupWindow.setHeight(200);
                } catch (NoClassDefFoundError | ClassCastException | NoSuchFieldException |
                         IllegalAccessException e) {
                    e.printStackTrace();
                }


                if (mapSpinner != null && mapSpinner.size() > 0) {
                    String[] res = mapSpinner.values().toArray(new String[0]);
                    ArrayAdapter<String> adapter = new ArrayAdapter<>(dialog.getContext(), android.R.layout.simple_spinner_item, res);
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_item);
                    spinner.setAdapter(adapter);

                    int spinnerPosition = adapter.getPosition(textData);
                    spinner.setSelection(spinnerPosition);

                    SpinnerDialogData spinnerDialogData = new SpinnerDialogData();
                    spinnerDialogData.setData(mapSpinner);
                    Log.e("setOperation", "map: " + mapSpinner);
                    spinner.setOnItemSelectedListener(spinnerDialogData);
                }

                Log.e("EditTextAndSpinner", "textData2: " + textData2);

                if (textData2 != null && !textData2.equals("")) {
                    editText2.setText(textData2);
                    editText2.setSelection(editText2.getText().length());

                    editText2.setSelectAllOnFocus(true);
                    editText2.selectAll();

                }

                ok.setOnClickListener(v -> {
                    result = Globals.getKeyForValueS(spinner.getSelectedItem().toString(), mapSpinner);
                    result2 = editText2.getText().toString();
                    Log.e("EditTextAndSpinner", "result: " + result);
                    Log.e("EditTextAndSpinner", "result2: " + result2);
                    listener.clicked();
                    dialog.dismiss();
                });

                break;
        }

        // Some callers supply the actual confirmation action later via setOk or setOkNotClose.
        if (listener == null && operation != Operations.TEXT) ok.setOnClickListener(null);

        // Очень важно: показываем клавиатуру ПОСЛЕ показа диалога
        dialog.setOnShowListener(d -> {
            if (editText.getVisibility() == View.VISIBLE) {
                editText.requestFocus();
                editText.postDelayed(() -> {
                    if (!dialog.isShowing()) return;
                    InputMethodManager imm = (InputMethodManager)
                            context.getSystemService(Context.INPUT_METHOD_SERVICE);
                    if (imm != null) {
                        imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT);
                    }
                }, 100);
            }
        });

        Log.e("setOperation", "All.result: " + result);
    }

    public void setOperationButtons(String button1, DialogClickListener listenerButton1, String button2, DialogClickListener listenerButton2) {
        operationLayout.setVisibility(View.VISIBLE);
        operationButton1.setVisibility(View.VISIBLE);
        operationButton2.setVisibility(View.VISIBLE);

        operationButton1.setText(button1);
        operationButton1.setOnClickListener(v -> listenerButton1.clicked());

        operationButton2.setText(button2);
        operationButton2.setOnClickListener(v -> listenerButton2.clicked());
    }

    public void setExpandableListView(MySimpleExpandableListAdapter adapter, DialogClickListener listener) {
        operationLayout.setVisibility(View.VISIBLE);
        ok.setVisibility(View.VISIBLE);
        ok.setText("Зберегти");

        expListView.setVisibility(View.VISIBLE);
        editText2.setVisibility(View.VISIBLE);
        editText2.setHint(TovarFieldLabels.ERROR_DESCRIPTION);

        expListView.setAdapter(adapter);
        expListView.setOnChildClickListener(getErrorExpandableListView());

        // Позиционирование адаптера на группе 22 и раскрытие её элементов
        if (adapter.group != -1) {
            expListView.expandGroup(adapter.group);
            expListView.setSelectedGroup(adapter.group);
        }

        ok.setOnClickListener(v -> {
            String res2 = editText2.getText().toString();
            String res = result;

            if (res != null && res.length() > 0) {
                if (res.equals("9") && res2.length() >= 15) {
                    Toast.makeText(context, "Перевірте опис помилки. Він має містити щонайменше 15 символів.", Toast.LENGTH_SHORT).show();
                } else {
                    result2 = res2;
                    listener.clicked();
                    dialog.dismiss();
                }
            } else {
                Toast.makeText(context, TovarFieldLabels.CHOOSE_ERROR, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private OnChildClickListener getErrorExpandableListView() {
        return (expandableListView, view, groupPos, childPos, l) -> {
            Map<String, String> map;
            map = (Map<String, String>) expandableListView.getExpandableListAdapter().getChild(groupPos, childPos);

            String str = map.get("itemName");
            String res = str.replace("* ", "");

            Toast.makeText(context, "Вибрана помилка: " + res, Toast.LENGTH_SHORT).show();

            result = ErrorRealm.getErrorDbByNm(res).getID();
            return false;
        };
    }


    /**
     * 27.01.2021
     * Устанавливаем данные для спинера 1
     */
    public void setOperationSpinnerData(Map<Integer, String> map) {
        mapSpinner = map;
    }

    /**
     * 27.01.2021
     * Устанавливаем данные для спинера 2
     */
    public void setOperationSpinner2Data(Map<Integer, String> map) {
        mapSpinner2 = map;
    }

    /**
     * 27.01.2021
     * Устанавливаем текстовую дату которую используем в классе
     */
    public void setOperationTextData(String data) {
        textData = data;
    }

    /**
     * 27.01.2021
     * Устанавливаем текстовую дату2 которую используем в классе
     */
    public void setOperationTextData2(String data) {
        textData2 = data;
    }


    public void setAdditionalOperation(RecyclerView.Adapter adapter, RecyclerView.LayoutManager layout) {
        if (adapter != null) {
            additionalOperationLayout.setVisibility(View.VISIBLE);
            rView.setVisibility(View.VISIBLE);
            textView42.setVisibility(View.VISIBLE);

//            GradientDrawable backgroundGradient = (GradientDrawable) rView.getBackground();
//            backgroundGradient.setStroke(2, Color.parseColor("#B1BCBE"));

            rView.setHasFixedSize(true);
            rView.setLayoutManager(layout);
            rView.setAdapter(adapter);
        }
    }

    public void setAdditionalOperationRecycler(RecyclerView.Adapter adapter, RecyclerView.LayoutManager layout) {
        additionalOperationLayout.setVisibility(View.VISIBLE);
        rView.setVisibility(View.VISIBLE);
        textView42.setVisibility(View.VISIBLE);

        GradientDrawable backgroundGradient = (GradientDrawable) rView.getBackground();
        backgroundGradient.setStroke(2, Color.parseColor("#B1BCBE"));

        rView.setHasFixedSize(true);
        rView.setLayoutManager(layout);
        rView.setAdapter(adapter);
    }

    public void setRecycler(RecyclerView.Adapter adapter, RecyclerView.LayoutManager layout) {
        if (adapter != null) {
            additionalOperationLayout.setVisibility(View.VISIBLE);
            recycler.setVisibility(View.VISIBLE);

            recycler.setLayoutManager(layout);
            recycler.setAdapter(adapter);
//            recycler.addItemDecoration(new DividerItemDecoration(recycler.getContext(), DividerItemDecoration.VERTICAL));
            recycler.addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override
                public void getItemOffsets(Rect outRect, View view, RecyclerView parent, RecyclerView.State state) {
                    // Задаем отступ снизу
                    outRect.bottom = 20; // Измените значение на ваше усмотрение
                }
            });
        }
    }

    public void setRecyclerFilterSearch() {
        editTextFilter.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                if (s.length() != 0) {
                    AdapterUtil adapter = (AdapterUtil) recycler.getAdapter();
                    adapter.getFilter().filter(s);
                    recycler.scheduleLayoutAnimation();
                }
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {

            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
        });
    }

    public void setOkText(CharSequence label) {
        ok.setText(label);
    }

    public void setOk(CharSequence setButtonText, DialogClickListener clickListener) {
        ok.setVisibility(View.VISIBLE);
        if (setButtonText != null) {
            setOkText(setButtonText);
        }
        ok.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
            dismiss();
        });
    }

    public void setOkRv(CharSequence setButtonText, DialogClickListener clickListener) {
        okRv.setVisibility(View.VISIBLE);
        if (setButtonText != null) {
            okRv.setText(setButtonText);
        }
        okRv.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
            dismiss();
        });
    }

    public void setOkNotClose(CharSequence setButtonText, DialogClickListener clickListener) {
        ok.setVisibility(View.VISIBLE);
        if (setButtonText != null) {
            ok.setText(setButtonText);
        }
        ok.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
        });
    }

    public void setOkRecycler(CharSequence setButtonText, DialogClickListener clickListener) {
        okRecycler.setVisibility(View.VISIBLE);
        if (setButtonText != null) {
            okRecycler.setText(setButtonText);
        }
        okRecycler.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
        });
    }

    public void setTxtLinkOk(CharSequence setButtonText, DialogClickListener clickListener) {
        txtLinkOk.setVisibility(View.VISIBLE);
        txtLinkOk.setPaintFlags(txtLinkOk.getPaintFlags() | Paint.UNDERLINE_TEXT_FLAG);
        if (setButtonText != null) {
            txtLinkOk.setText(setButtonText);
        }
        txtLinkOk.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
            dismiss();
        });
    }

    public void setCancel(CharSequence setButtonText, DialogClickListener clickListener) {
        cancel.setVisibility(View.VISIBLE);
        cancel.setText(setButtonText);
        cancel.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
        });
    }

    public void hideCancel() {
        cancel.setVisibility(View.GONE);
        cancel.setOnClickListener(null);
    }

    public void setUnlockMode(DialogClickListener clickListener) {
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            imgButtonLighting.getBackground().setTint(context.getColor(R.color.colorInetYellow));
//        } else {
//            imgButtonLighting.setBackgroundColor(Color.GREEN);
//        }
        imgButtonLighting.setVisibility(View.VISIBLE);
        imgButtonLighting.setColorFilter(Color.DKGRAY);
        imgButtonLighting.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
        });
    }

    public void setCancel2(CharSequence setButtonText, DialogClickListener clickListener) {
        cancel2.setVisibility(View.VISIBLE);
        cancel2.setText(setButtonText);
        cancel2.setOnClickListener(v -> {
            if (clickListener != null) clickListener.clicked();
        });
    }


    public void setDialogErrorColor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            drawable.setTint(context.getColor(R.color.red_error));
        }
    }

    public void setDialogColorRed() {
        drawable = context.getResources().getDrawable(R.drawable.shape_rounded_corner_red);
        layoutDialog.setBackground(drawable);
    }

    public void setDialogColorDefault() {
        drawable = context.getResources().getDrawable(R.drawable.shape_rounded_corner);
        layoutDialog.setBackground(drawable);
    }

    public void showFilter(DialogClickListener clickListener) {
        layoutFilter.setVisibility(View.VISIBLE);
        editTextFilter.setVisibility(View.VISIBLE);
        filter.setVisibility(View.VISIBLE);
        filter.setOnClickListener(v -> {

            // Хрень с датой по умолчанию для фильтра, но тут надо будет придумать какой-то регулятор ее
            // Данные для фильтра даты
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(System.currentTimeMillis());
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);

            Date dateFrom = cal.getTime();
            Date dateTo = Clock.timeLongToDAte(Clock.getDatePeriodLong(cal.getTime().getTime(), +7) / 1000);
            // Дата конец


            DialogFilter dialog = new DialogFilter(v.getContext(), Globals.SourceAct.NOTHING);
            dialog.setDates(dateFrom, dateTo);
            dialog.setRecycler();
            dialog.setClose(dialog::dismiss);
            dialog.setApply(() -> {
//                applyFilter(dialog);
                // Тут должен быть приниматься клик и фильтры
            });
            dialog.show();

            clickListener.clicked();
        });
    }


//    public void setDialogColorBack(){
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
//            drawable = context.getResources().getDrawable(R.drawable.shape_rounded_corner);
//        }
//    }

    // --------------------------

    /**
     * 11.01.2021
     */
    private boolean checkString(String s) {
        return s != null;
    }


    // --- R_E_T_U_R_N_E_D START ---

    /** Reject this numeric submission without closing the editor or clearing what was typed. */
    public void rejectNumberInput(String message) {
        result = null;
        editText.setError(message);
    }

    public String getOperationResult() {
        return result;
    }

    public String getOperationResult2() {
        return result2;
    }

    // --- R_E_T_U_R_N_E_D END ---


    /**
     * 25.01.2021
     */
    private class SpinnerDialogData implements AdapterView.OnItemSelectedListener {
        private Globals globals = new Globals();
        private String spinnerString = "";
        private Map<Integer, String> mapSpinner = new HashMap<>();

        public void setData(Map<Integer, String> data) {
            mapSpinner = data;
        }

        public void onItemSelected(AdapterView<?> parent,
                                   View view, int pos, long id) {
            try {
                String s = parent.getSelectedItem().toString();
                spinnerString = globals.getKeyForValueS(s, mapSpinner);
            } catch (Exception e) {
                // TODO Рассматривать ошибку
            }
        }

        public void onNothingSelected(AdapterView parent) {
        }
    }


    private String normalizeDecimalInput(String source) {
        if (source == null) return "";

        String text = source
                .trim()
                .replace(',', '.');

        StringBuilder result = new StringBuilder();
        boolean hasDot = false;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);

            if (Character.isDigit(ch)) {
                result.append(ch);
            } else if (ch == '.' && !hasDot) {
                if (result.length() == 0) {
                    result.append("0");
                }

                result.append('.');
                hasDot = true;
            }
        }

        return result.toString();
    }

    private String normalizeDecimalResult(String source) {
        String result = normalizeDecimalInput(source);

        while (result.endsWith(".")) {
            result = result.substring(0, result.length() - 1);
        }

        return result;
    }

    private boolean isValidDecimalResult(String value) {
        if (value == null) return false;

        String text = value.trim();

        if (text.isEmpty()) return false;
        if (text.equals(".")) return false;
        if (text.equals(",")) return false;

        return text.matches("\\d+(\\.\\d+)?");
    }
}
