package org.telegram.ui;

import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.AnigramConfig;
import org.telegram.messenger.AnigramBadgeController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.HeaderCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextDetailSettingsCell;
import org.telegram.ui.Cells.TextInfoPrivacyCell;
import org.telegram.ui.Components.RecyclerListView;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AnigramAdminActivity extends BaseFragment {
    private static final String API="https://rfgujzhganoqsuruxgoi.supabase.co/functions/v1/anigram-api";
    private static final String KEY="sb_publishable_J3KT0uxuVi7-VV0GgmNjFw_wKKY1_GC";
    private static final ExecutorService NETWORK=Executors.newSingleThreadExecutor();
    private RecyclerListView listView;
    private AdminAdapter adapter;
    private final ArrayList<Row> rows=new ArrayList<>();
    private String targetValue="";
    private String selectedBadge="developer";
    private JSONArray payments=new JSONArray();

    @Override public View createView(Context context) {
        if (UserConfig.getInstance(currentAccount).getClientUserId()!=AnigramConfig.OWNER_ID) {
            fragmentView=new android.widget.FrameLayout(context);
            AndroidUtilities.runOnUIThread(this::finishFragment);
            return fragmentView;
        }
        actionBar.setBackButtonImage(R.drawable.ic_ab_back);
        actionBar.setAllowOverlayTitle(true);
        actionBar.setTitle("Owner Panel");
        actionBar.setBackgroundColor(Theme.getColor(Theme.key_actionBarDefault));
        actionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick(){@Override public void onItemClick(int id){if(id==-1)finishFragment();}});
        listView=new RecyclerListView(context);
        listView.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        listView.setLayoutManager(new LinearLayoutManager(context));
        adapter=new AdminAdapter(context);
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((view,position)->onRowClick(position));
        fragmentView=listView;
        rebuildRows("Загрузка…","—");
        load();
        return fragmentView;
    }

    private void rebuildRows(String users,String pending) {
        rows.clear();
        rows.add(Row.header("Статистика сервера"));
        rows.add(Row.detail("Всего пользователей",users));
        rows.add(Row.detail("Ожидают TON-проверки",pending));
        rows.add(Row.action("Обновить данные",R.drawable.msg_retry,"refresh"));
        rows.add(Row.header("Управление значками"));
        rows.add(Row.detail("Цель значка",targetValue.isEmpty()?"Нажмите, чтобы ввести ID или @username":targetValue,"target"));
        rows.add(Row.detail("Тип значка",badgeLabel(),"badge"));
        rows.add(Row.action("Выдать значок",R.drawable.msg_add,"grant"));
        rows.add(Row.action("Забрать значок",R.drawable.msg_delete,"revoke"));
        rows.add(Row.header("Входящие TON-платежи"));
        if(payments.length()==0) rows.add(Row.info("Новых заявок на проверку TON пока нет"));
        else for(int i=0;i<payments.length();i++){
            JSONObject p=payments.optJSONObject(i); if(p==null)continue;
            String id=p.optString("id"), status=p.optString("status","unknown");
            String txHash=p.optString("transaction_hash","не указан");
            String amount=formatTon(paymentAmountTon(p));
            String who=p.optString("telegram_id",p.optString("user_id","—"));
            rows.add(Row.payment(amount+" · "+who, "Статус: "+status+" · заявка "+id,id,status,amount,who,txHash));
        }
        if(adapter!=null) adapter.notifyDataSetChanged();
    }

    private String badgeLabel(){
        if("official".equals(selectedBadge))return "Официальный • official";
        if("tester".equals(selectedBadge))return "Тестировщик • tester";
        if("supporter".equals(selectedBadge))return "Саппортер • supporter";
        return "Разработчик • developer";
    }

    private void onRowClick(int position){
        if(position<0||position>=rows.size())return;
        Row row=rows.get(position);
        if("refresh".equals(row.action))load();
        else if("target".equals(row.action))showTargetDialog();
        else if("badge".equals(row.action))showBadgePicker();
        else if("grant".equals(row.action))badgeAction(false);
        else if("revoke".equals(row.action))badgeAction(true);
        else if("payment".equals(row.action))showPayment(row);
    }

    private void showTargetDialog(){
        EditText input=new EditText(getParentActivity());
        input.setSingleLine(true); input.setInputType(InputType.TYPE_CLASS_TEXT);
        String targetHint = "official".equals(selectedBadge)
                ? "@anigram_official, @AnigramReleases или @anigramchat"
                : "developer".equals(selectedBadge)
                        ? "ID владельца или его @username"
                        : "ID пользователя, ID группы или @username";
        input.setHint(targetHint); input.setText(targetValue);
        new android.app.AlertDialog.Builder(getParentActivity()).setTitle("Цель значка").setView(input)
                .setPositiveButton("Сохранить",(d,w)->{targetValue=input.getText().toString().trim();rebuildRows("—","—");})
                .setNegativeButton("Отмена",null).show();
    }

    private void showBadgePicker(){
        String[] labels={"Разработчик • developer","Официальный • official","Тестировщик • tester","Саппортер • supporter"};
        String[] codes={"developer","official","tester","supporter"};
        int selected="official".equals(selectedBadge)?1:"tester".equals(selectedBadge)?2:"supporter".equals(selectedBadge)?3:0;
        new android.app.AlertDialog.Builder(getParentActivity()).setTitle("Тип значка").setSingleChoiceItems(labels,selected,(d,w)->{selectedBadge=codes[w];d.dismiss();rebuildRows("—","—");}).setNegativeButton("Отмена",null).show();
    }

    private void showPayment(Row row){
        if(!"pending".equals(row.status)){Toast.makeText(getParentActivity(),"Заявка уже обработана",Toast.LENGTH_SHORT).show();return;}
        new android.app.AlertDialog.Builder(getParentActivity()).setTitle("TON-платёж")
                .setMessage("Сумма: "+row.amount+"\nПользователь: "+row.who+"\nХэш/ID: "+row.id)
                .setPositiveButton("Подтвердить",(d,w)->review(row.id,"confirmed"))
                .setNegativeButton("Отклонить",(d,w)->review(row.id,"rejected")).setNeutralButton("Закрыть",null).show();
    }

    private void load(){
        Context c=getParentActivity(); if(c==null)return;
        String token=c.getSharedPreferences("anigram_private",Context.MODE_PRIVATE).getString("session_token","");
        if(token.isEmpty()){rebuildRows("Нет сессии","—");return;}
        NETWORK.execute(()->{try{
            JSONObject overview=request("/admin/overview","GET",null,token);
            JSONObject st=overview.optJSONObject("stats");
            JSONArray list=request("/admin/payments","GET",null,token).optJSONArray("payments");
            if(list==null)list=new JSONArray();
            String users=st==null?"—":String.valueOf(st.optInt("users"));
            String pending=st==null?"—":String.valueOf(st.optInt("pending_payments"));
            JSONArray result=list;
            AndroidUtilities.runOnUIThread(()->{payments=result;rebuildRows(users,pending);});
        }catch(Exception e){error(e.getMessage());}});
    }

    private static BigDecimal decimalValue(Object raw){
        if(raw==null||raw==JSONObject.NULL)return null;
        String value=String.valueOf(raw).trim().replace(',','.').replaceAll("(?i)\\s*TON\\s*$","").trim();
        try{return value.isEmpty()?null:new BigDecimal(value);}catch(Exception e){return null;}
    }
    private static BigDecimal paymentAmountTon(JSONObject p){
        BigDecimal nano=decimalValue(p.opt("amount_nano")); if(nano!=null)return nano.movePointLeft(9);
        for(String k:new String[]{"amount_ton","ton_amount","amount"}){BigDecimal v=decimalValue(p.opt(k));if(v!=null)return v;}
        return null;
    }
    private static String formatTon(BigDecimal value){return value==null?"—":value.setScale(2,RoundingMode.HALF_UP).toPlainString()+" TON";}

    private void review(String id,String status){
        JSONObject body=new JSONObject();try{body.put("payment_id",id);body.put("status",status);}catch(Exception e){return;}
        post("/admin/payment/review",body);
    }
    private void badgeAction(boolean revoke){
        String id=targetValue.trim();if(id.isEmpty()){error("Сначала укажи ID или @username");return;}
        if(revoke && ("developer".equals(selectedBadge) || "official".equals(selectedBadge))){
            error("Системные значки владельца и официальных ресурсов не снимаются через эту панель.");
            return;
        }
        if("official".equals(selectedBadge)){
            String username=id.replaceFirst("^@","");
            if(!"anigram_official".equalsIgnoreCase(username)
                    && !"AnigramReleases".equalsIgnoreCase(username)
                    && !"anigramchat".equalsIgnoreCase(username)){
                error("Для официального значка укажи один из официальных @username Anigram.");
                return;
            }
        }
        JSONObject body=new JSONObject();try{
            if(id.startsWith("@")||id.matches("[A-Za-z][A-Za-z0-9_]{4,31}"))body.put("username",id.replaceFirst("^@",""));
            else if(id.matches("-?[0-9]+")&&!"0".equals(id))body.put("telegram_id",id);
            else{error("Некорректный ID или @username");return;}
            body.put("badge_code",selectedBadge);body.put("action",revoke?"revoke":"assign");
        }catch(Exception e){return;}
        post("/admin/badges/assign",body,id);
    }
    private void post(String path,JSONObject body){ post(path,body,null); }
    private void post(String path,JSONObject body,String badgeTarget){
        Context c=getParentActivity();if(c==null)return;
        String token=c.getSharedPreferences("anigram_private",Context.MODE_PRIVATE).getString("session_token","");
        NETWORK.execute(()->{try{
            JSONObject response=request(path,"POST",body,token);
            if(!response.optBoolean("ok",false))throw new Exception(response.optString("error","Сервер не подтвердил операцию"));
            if(badgeTarget!=null){String resolved=response.optString("target_telegram_id",badgeTarget);try{long peerId=Long.parseLong(resolved);if(peerId>0)AnigramBadgeController.clearCachedBadge(getParentActivity(),peerId);}catch(Exception ignored){}}
            AndroidUtilities.runOnUIThread(()->{Context activity=getParentActivity();if(activity!=null)Toast.makeText(activity,"Операция подтверждена сервером",Toast.LENGTH_SHORT).show();load();});
        }catch(Exception e){error(e.getMessage());}});
    }
    private JSONObject request(String path,String method,JSONObject body,String token)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();c.setRequestMethod(method);c.setConnectTimeout(15000);c.setReadTimeout(20000);
        c.setRequestProperty("apikey",KEY);c.setRequestProperty("Accept","application/json");c.setRequestProperty("Authorization","Bearer "+token);
        if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");try(java.io.OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
        int code=c.getResponseCode();InputStream in=code>=200&&code<400?c.getInputStream():c.getErrorStream();StringBuilder out=new StringBuilder();
        if(in!=null)try(BufferedReader br=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=br.readLine())!=null)out.append(line);}
        c.disconnect();JSONObject result=new JSONObject(out.length()==0?"{}":out.toString());if(code<200||code>=300)throw new Exception(result.optString("error","HTTP "+code));return result;
    }
    private void error(String message){AndroidUtilities.runOnUIThread(()->{Context c=getParentActivity();if(c!=null)new android.app.AlertDialog.Builder(c).setTitle("Owner Panel").setMessage(message==null?"Ошибка запроса":message).setPositiveButton("OK",null).show();});}

    private class AdminAdapter extends RecyclerListView.SelectionAdapter{
        private final Context context; AdminAdapter(Context c){context=c;}
        @Override public int getItemCount(){return rows.size();}
        @Override public int getItemViewType(int p){return rows.get(p).type;}
        @Override public boolean isEnabled(RecyclerView.ViewHolder h){int p=h.getAdapterPosition();return p>=0&&(rows.get(p).action!=null);}
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup parent,int type){
            View v=type==0?new HeaderCell(context):type==1?new TextDetailSettingsCell(context):type==4?new TextInfoPrivacyCell(context):new TextCell(context);
            return new RecyclerListView.Holder(v);
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder holder,int position){
            Row r=rows.get(position);View v=holder.itemView;
            if(v instanceof HeaderCell)((HeaderCell)v).setText(r.title);
            else if(v instanceof TextDetailSettingsCell)((TextDetailSettingsCell)v).setTextAndValue(r.title,r.value,position!=rows.size()-1);
            else if(v instanceof TextInfoPrivacyCell)((TextInfoPrivacyCell)v).setText(r.title);
            else if(v instanceof TextCell){TextCell cell=(TextCell)v;if(r.type==3)cell.setTextAndIcon(r.title,r.icon,position!=rows.size()-1);else cell.setTextAndValue(r.title,r.value,true);}
        }
    }
    private static class Row{
        int type,icon;String title,value,action,id,status,amount,who,txHash;
        static Row header(String t){Row r=new Row();r.type=0;r.title=t;return r;}
        static Row detail(String t,String v){return detail(t,v,null);}
        static Row detail(String t,String v,String a){Row r=new Row();r.type=1;r.title=t;r.value=v;r.action=a;return r;}
        static Row action(String t,int i,String a){Row r=new Row();r.type=3;r.title=t;r.icon=i;r.action=a;return r;}
        static Row info(String t){Row r=new Row();r.type=4;r.title=t;return r;}
        static Row payment(String t,String v,String id,String status,String amount,String who,String txHash){Row r=new Row();r.type=2;r.title=t;r.value=v;r.action="payment";r.id=id;r.status=status;r.amount=amount;r.who=who;r.txHash=txHash;return r;}
    }
}
