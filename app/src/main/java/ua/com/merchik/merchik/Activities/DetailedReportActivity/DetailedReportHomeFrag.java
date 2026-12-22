package ua.com.merchik.merchik.Activities.DetailedReportActivity;

import static ua.com.merchik.merchik.Activities.DetailedReportActivity.DetailedReportActivity.NEED_UPDATE_UI_REQUEST;
import static ua.com.merchik.merchik.Options.Options.ConductMode.SALARY_CUT;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Html;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.gson.Gson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import ua.com.merchik.merchik.Activities.Features.FeaturesActivity;
import ua.com.merchik.merchik.Activities.Features.ui.ComposeFunctions;
import ua.com.merchik.merchik.Clock;
import ua.com.merchik.merchik.FabYoutube;
import ua.com.merchik.merchik.Globals;
import ua.com.merchik.merchik.Options.OptionControl;
import ua.com.merchik.merchik.Options.Options;
import ua.com.merchik.merchik.R;
import ua.com.merchik.merchik.Recyclers.KeyValueData;
import ua.com.merchik.merchik.Recyclers.KeyValueListAdapter;
import ua.com.merchik.merchik.Translate;
import ua.com.merchik.merchik.Utils.CustomString;
import ua.com.merchik.merchik.ViewHolders.Clicks;
import ua.com.merchik.merchik.WorkPlan;
import ua.com.merchik.merchik.data.Database.Room.CustomerSDB;
import ua.com.merchik.merchik.data.Database.Room.TovarGroupSDB;
import ua.com.merchik.merchik.data.OptionMassageType;
import ua.com.merchik.merchik.data.RealmModels.OptionsDB;
import ua.com.merchik.merchik.data.RealmModels.ThemeDB;
import ua.com.merchik.merchik.data.RealmModels.WpDataDB;
import ua.com.merchik.merchik.dataLayer.ContextUI;
import ua.com.merchik.merchik.dataLayer.ModeUI;
import ua.com.merchik.merchik.database.realm.RealmManager;
import ua.com.merchik.merchik.database.realm.tables.ThemeRealm;
import ua.com.merchik.merchik.database.realm.tables.WpDataRealm;
import ua.com.merchik.merchik.database.room.RoomManager;
import ua.com.merchik.merchik.features.main.DBViewModels.OptionsDBViewModel;


@SuppressLint("ValidFragment")
//@AndroidEntryPoint // Аннотация для поддержки Hilt
public class DetailedReportHomeFrag extends Fragment {

    //    private static AppCompatActivity mContext;
    private WpDataDB wpDataDB;

//    private GoogleMap map;

    private Float spotLat;
    private Float spotLon;

    private FabYoutube fabYoutube = new FabYoutube();
    private FloatingActionButton fabYouTube;
    private TextView badgeTextView;
    public static final Integer[] DetailedReportHomeFrag_VIDEO_LESSONS = new Integer[]{819, 4456};

    // Интерфейс
    TextView textDRDateV, textDRAddrV, textDRCustV, textDRMercV, textTheme;
    TextView textDRDate, textDRAddr, textDRCust, textDRMerc, textDROptions;

    LinearLayout option_signal_layout2;
    private RecyclerView recycler;

    private ComposeView composeView;
    private ComposeView composeMap;
    private static CommentViewModel viewModel;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public DetailedReportHomeFrag() {
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag/1", "create");
    }

    public static DetailedReportHomeFrag newInstance() {
        //        Bundle args = new Bundle();
//        args.putParcelable("wpDataDB", wpDataDB);
////        mContext = context;
//        fragment.setArguments(args);
//        viewModel = commentViewModel;
        return new DetailedReportHomeFrag();
    }


    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onAttach");
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onCreate");

        viewModel = new ViewModelProvider(requireActivity()).get(CommentViewModel.class);

        OpinionDataHolder.Companion.instance().init();
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onActivityCreated");
    }

    @Override
    public void onStart() {
        super.onStart();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onStart");
    }

    @Override
    public void onResume() {
        super.onResume();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onResume");
    }

    @Override
    public void onPause() {
        super.onPause();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onPause");
    }

    @Override
    public void onStop() {
        super.onStop();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onStop");
    }

    @Override
    public void onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroyView();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onDestroyView");
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onDestroy");
    }

    @Override
    public void onDetach() {
        super.onDetach();
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag", "onDetach");
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {

        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag/onCreateView", "inflater: " + inflater);
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag/onCreateView", "container: " + container);
        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag/onCreateView", "create: " + savedInstanceState);

        View v = inflater.inflate(R.layout.fragment_dr_home, container, false);

        Globals.writeToMLOG("INFO", "DetailedReportHomeFrag/onCreateView", "v: " + v);

        try {

            fabYouTube = v.findViewById(R.id.fab);
            badgeTextView = v.findViewById(R.id.badge_text_view_tar);

            textDRDate = v.findViewById(R.id.textDRDate);
            textDRAddr = v.findViewById(R.id.textDRAddr);
            textDRCust = v.findViewById(R.id.textDRCust);
            textDRMerc = v.findViewById(R.id.textDRMerc);
            textDROptions = v.findViewById(R.id.textDROptions);

            textDRDateV = v.findViewById(R.id.textDRDateVal);
            textDRAddrV = v.findViewById(R.id.textDRAddrVal);
            textDRCustV = v.findViewById(R.id.textDRCustVal);
            textDRMercV = v.findViewById(R.id.textDRMercVal);
            option_signal_layout2 = v.findViewById(R.id.option_signal_layout2);
            option_signal_layout2.setOnClickListener(view -> openConductDialog());
            recycler = v.findViewById(R.id.recycler);
            composeView = v.findViewById(R.id.composeView);
            composeMap = v.findViewById(R.id.composeMapView);

            viewModel.getWpDataDB().observe(getViewLifecycleOwner(), data -> {
                if (data != null) {
                    wpDataDB = data;

                    WorkPlan workPlan = new WorkPlan();
                    LinearLayout ll = workPlan.getOptionLinearLayout(requireContext(), workPlan.getWpOpchetId(wpDataDB));
                    textDRDateV.setText(Clock.getHumanTimeYYYYMMDD(wpDataDB.getDt().getTime() / 1000));
                    textDRAddrV.setText(wpDataDB.getAddr_txt());
                    textDRCustV.setText(getCustomerLabel(wpDataDB));
                    textDRMercV.setText(wpDataDB.getUser_txt());

                    option_signal_layout2.removeAllViews();
                    option_signal_layout2.addView(ll);

                    if (recycler.getLayoutManager() == null) {
                        recycler.setLayoutManager(new LinearLayoutManager(getContext(), LinearLayoutManager.VERTICAL, false));
                    }
                    recycler.setAdapter(new KeyValueListAdapter(createKeyValueData(wpDataDB, calculateTotalPenaltyString(wpDataDB, false))));

                    try {
                        spotLat = Float.parseFloat(wpDataDB.getAddr_location_xd());
                    } catch (Exception e) {
                        spotLat = 0f;
                    }

                    try {
                        spotLon = Float.parseFloat(wpDataDB.getAddr_location_yd());
                    } catch (Exception e) {
                        spotLon = 0f;
                    }

//                    spotLat = Float.valueOf(wpDataDB.getAddr_location_xd());
//                    spotLon = Float.valueOf(wpDataDB.getAddr_location_yd());

                    Log.e("DetailedReportHomeFrag", "onCreateView.spotLat: " + spotLat);
                    Log.e("DetailedReportHomeFrag", "onCreateView.spotLon: " + spotLon);

//                    SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
//                            .findFragmentById(R.id.mapView2);
//
//                    Log.e("DetailedReportHomeFrag", "SupportMapFragment: " + mapFragment);
//
//                    if (mapFragment != null) {
//                        mapFragment.getMapAsync(googleMap -> {
//                            map = googleMap;
//                            updateMap();
//                        });
//                    }

                    setTransleted();
                    ComposeFunctions.setContentOpinion(composeView, wpDataDB, viewModel);
                    StoresMapFromMapsHostKt.attachStoresMapFromMaps(composeMap, wpDataDB);
                    refreshPenaltyAfterFirstRender(wpDataDB);


                    fabYoutube.setFabVideo(fabYouTube, DetailedReportHomeFrag_VIDEO_LESSONS, () -> fabYoutube.showYouTubeFab(fabYouTube, badgeTextView, DetailedReportHomeFrag_VIDEO_LESSONS));
                    fabYoutube.showYouTubeFab(fabYouTube, badgeTextView, DetailedReportHomeFrag_VIDEO_LESSONS);
                }
            });
        } catch (Exception e) {
            Log.e("DetailedReportHomeFrag", "Exception e: " + e);
        }

        return v;
    }

    private String getCustomerLabel(WpDataDB data) {
        String name = data.getClient_txt();
        try {
            if (RoomManager.SQL_DB != null && data.getClient_id() != null) {
                CustomerSDB customer = RoomManager.SQL_DB.customerDao().getById(data.getClient_id());
                if (customer != null && customer.mainTovGrp != null && customer.mainTovGrp > 0) {
                    TovarGroupSDB group = RoomManager.SQL_DB.tovarGroupDao().getById(customer.mainTovGrp);
                    return formatCustomerLabel(name, group == null ? null : group.nm);
                }
            }
        } catch (Exception e) {
            Globals.writeToMLOG("ERROR", "DetailedReportHomeFrag/getCustomerLabel", "Exception: " + e);
        }
        return formatCustomerLabel(name, null);
    }

    static String formatCustomerLabel(String name, String groupName) {
        String customer = name == null ? "" : name.trim();
        String group = groupName == null ? "" : groupName.trim();
        if (customer.isEmpty() || group.isEmpty() || "0".equals(group) || "null".equalsIgnoreCase(group)) {
            return customer;
        }
        String suffix = " (" + group + ")";
        return customer.endsWith(suffix) ? customer : customer + suffix;
    }

    private void setTransleted() {
        textDRDate.setText(Translate.translationText(8029, getString(R.string.date)));
        textDRAddr.setText(Translate.translationText(1101, getString(R.string.address)) + ":");
        textDRCust.setText(Translate.translationText(8030, getString(R.string.customer)));
        textDRMerc.setText(Translate.translationText(8031, getString(R.string.performer)));
        textDROptions.setText(Translate.translationText(8032, getString(R.string.options)));
    }


    /*Заполнение данных над картой*/
    private List<KeyValueData> createKeyValueData(WpDataDB wpDataDB, String totalPenaltyString) {
        List<KeyValueData> result = new ArrayList<>();

        result.add(themeData(wpDataDB));
        result.add(statusData(wpDataDB));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8023, "<b>Премия (план):</b>")), wpDataDB.getCash_ispolnitel() + " грн.", null));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8024, "<b>Снижение (по опциям):</b>")), Html.fromHtml("<font color='" + CustomString.errorColorHtml(requireContext()) + "'><u>" + totalPenaltyString + "</u></font>" + " грн."), this::openOptionsUFMD));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8025, "<b>Премия (факт):</b>")), wpDataDB.cash_fact + " грн.", null));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8026, "<b>Продолж. работ (по документу):</b>")),
                CustomString.getTimeDifference(wpDataDB.getVisit_end_dt(), wpDataDB.getVisit_start_dt()), null));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8027, "<b>Продолж. работ (средняя):</b>")), "", null));
        result.add(new KeyValueData(Html.fromHtml(Translate.translationText(8028, "<b>Стоимость часа:</b>")), "", null));

        return result;
    }

    private void refreshPenaltyAfterFirstRender(WpDataDB sourceWpDataDB) {
        long sourceDad2 = sourceWpDataDB.getCode_dad2();
        mainHandler.removeCallbacksAndMessages(null);
        mainHandler.postDelayed(() -> {
            if (!isAdded() || recycler == null || wpDataDB == null || wpDataDB.getCode_dad2() != sourceDad2) {
                return;
            }

            String totalPenaltyString = calculateTotalPenaltyString(wpDataDB, true);
            recycler.setAdapter(new KeyValueListAdapter(createKeyValueData(wpDataDB, totalPenaltyString)));
        }, 350);
    }

    private String calculateTotalPenaltyString(WpDataDB wpDataDB, boolean refreshOptionControls) {
        if (wpDataDB == null || wpDataDB.getClient_start_dt() <= 10000) {
            return "0.00";
        }

        List<OptionsDB> optionsDBList = RealmManager.getOptionsByDad2(wpDataDB.getCode_dad2());
        if (refreshOptionControls) {
            for (OptionsDB optionsDB : optionsDBList) {
                new Options().optionControl(getContext(), wpDataDB, optionsDB, null, Options.NNKMode.NULL_AND_COLLUM_A_B, new OptionControl.UnlockCodeResultListener() {
                    @Override
                    public void onUnlockCodeSuccess() {

                    }

                    @Override
                    public void onUnlockCodeFailure() {

                    }
                });
            }
            optionsDBList = RealmManager.getOptionsByDad2(wpDataDB.getCode_dad2());
        }

        BigDecimal totalPenalty = optionsDBList.stream()
                .map(OptionsDB::getSumPenalty)
                .filter(value -> value != null && !value.trim().isEmpty())
                .map(value -> {
                    try {
                        return new BigDecimal(value.replace(",", "."));
                    } catch (NumberFormatException e) {
                        return BigDecimal.ZERO;
                    }
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return totalPenalty.toPlainString();
    }

    /*Заполнение строки: Тема*/
    private KeyValueData themeData(WpDataDB wpDataDB) {
        CharSequence key;
        CharSequence value;

        key = Html.fromHtml(Translate.translationText(8021, "<b>Тема:</b>"));

        int themeId = wpDataDB.getTheme_id();
        ThemeDB themeDB = ThemeRealm.getThemeById(String.valueOf(themeId));
        if (themeId == 998) {
            value = themeDB.getNm();
            Log.d("ADD_OPINION_FROM_DETAIL", "themeId: " + value);
        } else {
            value = Html.fromHtml("<font color='" + CustomString.errorColorHtml(requireContext()) + "'>" + themeDB.getNm() + "</font>");
        }

        return new KeyValueData(key, value, null);
    }

    /*Заполнение строки: Статус отчёта*/
    private KeyValueData statusData(WpDataDB wpDataDB) {
        CharSequence key = Html.fromHtml(Translate.translationText(8022, "<b>Статус отчёта:</b>"));
        CharSequence value;

        if (wpDataDB.getStatus() == 1) {
            value = Html.fromHtml("<font color='" + CustomString.goodColorHtml(requireContext()) + "'>Проведено</font>");
        } else {
            value = Html.fromHtml("<font color='" + CustomString.errorColorHtml(requireContext()) + "'>Не проведено</font>");
        }

        return new KeyValueData(key, value, null);
    }


//    private void updateMap() {
//        Log.e("DetailedReportHomeFrag", "updateMap.spotLat: " + spotLat);
//        Log.e("DetailedReportHomeFrag", "updateMap.spotLon: " + spotLon);
//
//        if (map == null) return;
//        map.getUiSettings().setScrollGesturesEnabled(false);
//        if (spotLat != null && spotLon != null) {
//            LatLng coord = new LatLng(spotLat, spotLon);
//            map.addMarker(new MarkerOptions()
//                    .position(coord)
//                    .title(wpDataDB.getAddr_txt())
//                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN))
//            );
//
//            LatLng coordUser = new LatLng(Globals.CoordX, Globals.CoordY);
//            map.addMarker(new MarkerOptions()
//                    .position(coordUser)
//                    .title("Ваше місце розташування")
//                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)));
//
//            CameraPosition camPos = new CameraPosition.Builder()
//                    .target(coord)
//                    .zoom(14)
//                    .build();
//            CameraUpdate camUpd3 = CameraUpdateFactory.newCameraPosition(camPos);
//            map.animateCamera(camUpd3);
//        }
//    }

    private SpannableString createLinkedString(String msg) {
        SpannableString res = new SpannableString(msg);
        ClickableSpan clickableSpan = new ClickableSpan() {
            @Override
            public void onClick(View textView) {
                openConductDialog();
            }

            @Override
            public void updateDrawState(TextPaint ds) {
                super.updateDrawState(ds);
                ds.setUnderlineText(false);
            }
        };
        res.setSpan(clickableSpan, 0, msg.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return res;
    }

    private void openOptionsUFMD() {
        Intent intent = new Intent(requireActivity(), FeaturesActivity.class);
        Bundle bundle = new Bundle();
        bundle.putString("viewModel", OptionsDBViewModel.class.getCanonicalName());
        bundle.putString("contextUI", ContextUI.OPTIONS.toString());
        bundle.putString("modeUI", ModeUI.DEFAULT.toString());
        bundle.putString("dataJson", new Gson().toJson(wpDataDB.getCode_dad2()));
        bundle.putString("title", "Опции");
        bundle.putString("subTitle", "Перечень опций. Красным отмечены невыполненные опции (действия исполнителя) и суммы которые вы можете получить дополнительно выполнив эти опции  (действия).");
        intent.putExtras(bundle);
        ActivityCompat.startActivityForResult(requireActivity(), intent, NEED_UPDATE_UI_REQUEST, null);

    }

    private void openConductDialog() {
        WorkPlan workPlan = new WorkPlan();
        List<OptionsDB> opt = workPlan.getOptionButtons2(workPlan.getWpOpchetId(wpDataDB), wpDataDB.getId());
        WpDataDB wp = WpDataRealm.getWpDataRowByDad2Id(wpDataDB.getCode_dad2());
        new Options().conduct(getContext(), wp, opt, SALARY_CUT, new Clicks.click() {
            @Override
            public <T> void click(T data) {
                OptionsDB optionsDB = (OptionsDB) data;
                OptionMassageType msgType = new OptionMassageType();
                msgType.type = OptionMassageType.Type.DIALOG;
                new Options().optControl(getContext(), wp, optionsDB, Integer.parseInt(optionsDB.getOptionControlId()), null, msgType, Options.NNKMode.CHECK, new OptionControl.UnlockCodeResultListener() {
                    @Override
                    public void onUnlockCodeSuccess() {

                    }

                    @Override
                    public void onUnlockCodeFailure() {

                    }
                });
            }
        });
    }


}
