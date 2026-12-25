package org.telegram.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.widget.*;
import android.text.InputType;
import android.view.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.AnigramConfig;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCell;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AnigramAdminActivity extends BaseFragment {
    private static final String API="https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String KEY="sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final ExecutorService NETWORK=Executors.newSingleThreadExecutor();
    private LinearLayout root, payments;
    private TextView stats;
    private EditText userId;
    private Spinner badge;

    @Override public View createView(Context context) {
        if (UserConfig.getInstance(currentAccount).getClientUserId() != AnigramConfig.OWNER_ID) {
            FrameLayout denied = new FrameLayout(context);
            fragmentView = denied;
            AndroidUtilities.runOnUIThread(() -> finishFragment());
            return fragmentView;
        }
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Owner Panel");
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick(){@Override public void onItemClick(int id){if(id==-1)finishFragment();}});
        ScrollView scroll=new ScrollView(context);
        root=new LinearLayout(context); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(16),dp(16),dp(24));
        root.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        scroll.addView(root,new ScrollView.LayoutParams(-1,-2));
        text("ANIGRAM · OWNER PANEL",20,true);
        text("Доступ разрешён только владельцу. Сервер дополнительно проверяет роль OWNER.",14,false);
        heading("СТАТИСТИКА"); stats=text("Загрузка…",14,false);
        TextCell refresh=new TextCell(context); refresh.setTextAndIcon("Обновить статистику",R.drawable.msg_retry,true); root.addView(refresh,lp()); refresh.setOnClickListener(v->load());
        heading("TON-ПЛАТЕЖИ"); payments=new LinearLayout(context); payments.setOrientation(LinearLayout.VERTICAL); root.addView(payments,lp());
        heading("УПРАВЛЕНИЕ ЗНАЧКАМИ");
        userId=new EditText(context); userId.setSingleLine(true); userId.setInputType(InputType.TYPE_CLASS_TEXT); userId.setHint("Telegram ID, -100… или @username"); root.addView(userId,lp());
        badge=new Spinner(context); badge.setAdapter(new ArrayAdapter<>(context,android.R.layout.simple_spinner_dropdown_item,new String[]{"developer","official","supporter","verified","founder","early_supporter"})); root.addView(badge,lp());
        LinearLayout row=new LinearLayout(context);
        TextCell grant=new TextCell(context); grant.setTextAndIcon("Выдать значок",R.drawable.msg_add,true); root.addView(grant,lp()); TextCell revoke=new TextCell(context); revoke.setTextAndIcon("Забрать значок",R.drawable.msg_delete,false); root.addView(revoke,lp());
        grant.setOnClickListener(v->badgeAction(false)); revoke.setOnClickListener(v->badgeAction(true));
        fragmentView=scroll; load(); return fragmentView;
    }

    private void load() {
        Context c=getParentActivity(); if(c==null)return;
        String token=c.getSharedPreferences("anigram_private",Context.MODE_PRIVATE).getString("session_token","");
        if(token.isEmpty()){stats.setText("Сначала подключи аккаунт через «Подключить сервер Anigram».");return;}
        stats.setText("Загрузка…");
        NETWORK.execute(()->{try{
            JSONObject overview=request("/admin/overview","GET",null,token);
            JSONObject st=overview.optJSONObject("stats");
            JSONArray list=request("/admin/payments","GET",null,token).optJSONArray("payments");
            if(list==null)list=new JSONArray();
            BigDecimal total=BigDecimal.ZERO;
            for(int i=0;i<list.length();i++){
                JSONObject item=list.optJSONObject(i);
                if(item!=null&&"confirmed".equals(item.optString("status"))){
                    BigDecimal amount=paymentAmountTon(item);
                    if(amount!=null) total=total.add(amount);
                }
            }
            String summary="Пользователи: "+(st==null?"—":st.optInt("users"))+
                "\nОнлайн: API не предоставляет"+
                "\nОжидают TON: "+(st==null?"—":st.optInt("pending_payments"))+
                "\nПодтверждено: "+(st==null?"—":st.optInt("confirmed_payments"))+
                "\nСумма подтверждённых: "+formatTon(total);
            JSONArray finalList=list;
            AndroidUtilities.runOnUIThread(()->{if(stats!=null){stats.setText(summary);render(finalList);}});
        }catch(Exception e){error(e.getMessage());}});
    }

    private void render(JSONArray list) {
        payments.removeAllViews();
        if(list.length()==0){textTo(payments,"Платежей пока нет.",14,false);return;}
        for(int i=0;i<list.length();i++){
            JSONObject p=list.optJSONObject(i); if(p==null)continue;
            String id=p.optString("id"), status=p.optString("status","unknown");
            String amount=formatTon(paymentAmountTon(p));
            String who=p.optString("telegram_id",p.optString("user_id","—"));
            TextCell b=new TextCell(getParentActivity()); b.setTextAndValue(amount+" · "+status,"ID: "+who,true);
            payments.addView(b,lp()); b.setOnClickListener(v->{
                if(!"pending".equals(status)){Toast.makeText(getParentActivity(),"Платёж уже обработан.",Toast.LENGTH_SHORT).show();return;}
                new android.app.AlertDialog.Builder(getParentActivity()).setTitle("TON-платёж")
                    .setMessage("Сумма: "+amount+"\nПользователь: "+who)
                    .setPositiveButton("Подтвердить",(d,w)->review(id,"confirmed"))
                    .setNegativeButton("Отклонить",(d,w)->review(id,"rejected"))
                    .setNeutralButton("Отмена",null).show();
            });
        }
    }

    private static BigDecimal decimalValue(Object raw) {
        if (raw == null || raw == JSONObject.NULL) return null;
        String value = String.valueOf(raw).trim().replace(',', '.').replaceAll("(?i)\\s*TON\\s*$", "").trim();
        if (value.isEmpty() || "null".equalsIgnoreCase(value)) return null;
        try { return new BigDecimal(value); } catch (NumberFormatException ignored) { return null; }
    }

    private static BigDecimal paymentAmountTon(JSONObject payment) {
        BigDecimal nano = decimalValue(payment.opt("amount_nano"));
        if (nano != null) return nano.movePointLeft(9);
        for (String key : new String[]{"amount_ton", "ton_amount", "amount"}) {
            BigDecimal amount = decimalValue(payment.opt(key));
            if (amount != null) return amount;
        }
        return null;
    }

    private static String formatTon(BigDecimal amount) {
        return amount == null ? "—" : amount.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TON";
    }

    private void review(String id,String status){JSONObject body=new JSONObject();try{body.put("payment_id",id);body.put("status",status);}catch(Exception e){return;}post("/admin/payment/review",body);}
    private void badgeAction(boolean revoke){
        String id=userId.getText().toString().trim(); if(id.isEmpty()){userId.setError("Введи ID или @username");return;}
        JSONObject body=new JSONObject();try{
            if (id.startsWith("@") || id.matches("[A-Za-z][A-Za-z0-9_]{4,31}")) body.put("username", id.replaceFirst("^@", ""));
            else if (id.matches("-?[0-9]+") && !"0".equals(id)) body.put("telegram_id", id);
            else { userId.setError("Введи корректный ID или @username"); return; }
            body.put("badge_code",String.valueOf(badge.getSelectedItem()));body.put("action",revoke?"revoke":"assign");
        }catch(Exception e){return;}
        post("/admin/badges/assign",body);
    }
    private void post(String path,JSONObject body){
        Context c=getParentActivity();if(c==null)return;
        String token=c.getSharedPreferences("anigram_private",Context.MODE_PRIVATE).getString("session_token","");
        NETWORK.execute(()->{try{request(path,"POST",body,token);AndroidUtilities.runOnUIThread(()->{Toast.makeText(getParentActivity(),"Готово.",Toast.LENGTH_SHORT).show();load();});}catch(Exception e){error(e.getMessage());}});
    }
    private JSONObject request(String path,String method,JSONObject body,String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();
        c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(20000);
        c.setRequestProperty("apikey",KEY);c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+token);
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");c.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));}
        int code=c.getResponseCode();InputStream in=code>=200&&code<400?c.getInputStream():c.getErrorStream();StringBuilder out=new StringBuilder();
        if(in!=null)try(BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null)out.append(line);}
        c.disconnect();JSONObject result=new JSONObject(out.length()==0?"{}":out.toString());
        if(code<200||code>=300)throw new Exception(result.optString("error","HTTP "+code));return result;
    }
    private void error(String message){AndroidUtilities.runOnUIThread(()->{Context c=getParentActivity();if(c!=null)new android.app.AlertDialog.Builder(c).setTitle("Owner Panel").setMessage(message==null?"Ошибка запроса":message).setPositiveButton("OK",null).show();});}
    private TextView text(String value,int size,boolean bold){return textTo(root,value,size,bold);}
    private TextView textTo(LinearLayout parent,String value,int size,boolean bold){TextView t=new TextView(getParentActivity());t.setText(value);t.setTextSize(size);t.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText));if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(0,dp(7),0,dp(7));parent.addView(t,lp());return t;}
    private void heading(String value){TextView t=text(value,15,true);t.setPadding(0,dp(18),0,dp(6));}
    private LinearLayout.LayoutParams lp(){return new LinearLayout.LayoutParams(-1,-2);}
    private int dp(float v){return AndroidUtilities.dp(v);}
}
