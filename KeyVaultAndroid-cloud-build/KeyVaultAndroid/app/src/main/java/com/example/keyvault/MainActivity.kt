package com.example.keyvault

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.security.SecureRandom

class MainActivity : Activity() {
    private val bg = Color.rgb(9,14,24); private val panel=Color.rgb(18,27,42); private val cyan=Color.rgb(92,225,230); private val white=Color.WHITE; private val muted=Color.rgb(160,177,198)
    private var items = mutableListOf<Credential>()
    private lateinit var root: LinearLayout
    private val rng=SecureRandom()
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); window.statusBarColor=bg; window.navigationBarColor=bg; showGate() }
    private fun base(title:String) {
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,20,22,24); setBackgroundColor(bg) }
        val scroll=ScrollView(this); scroll.addView(root); setContentView(scroll)
        text("◈  KEYVAULT",22,cyan,true); text(title,17,white,true); text("本地加密 · 离线优先 · AES-256-GCM",12,muted,false)
        space(18)
    }
    private fun text(s:String,size:Int,color:Int,bold:Boolean=false): TextView = TextView(this).apply { text=s; textSize=size.toFloat(); setTextColor(color); if(bold) setTypeface(typeface,android.graphics.Typeface.BOLD); setPadding(0,5,0,7); root.addView(this) }
    private fun space(h:Int){ root.addView(View(this),LinearLayout.LayoutParams(1,h)) }
    private fun field(hint:String, secret:Boolean=false): EditText = EditText(this).apply { this.hint=hint; setHintTextColor(muted); setTextColor(white); textSize=15f; setSingleLine(true); inputType=if(secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT; setPadding(16,9,16,9); background=android.graphics.drawable.GradientDrawable().apply { setColor(panel); cornerRadius=18f; setStroke(1,Color.rgb(45,62,83)) }; root.addView(this,LinearLayout.LayoutParams(-1,54).apply { bottomMargin=10 }) }
    private fun button(label:String, action:()->Unit, primary:Boolean=true) { val b=Button(this).apply { text=label; isAllCaps=false; textSize=14f; setTextColor(if(primary) bg else cyan); background=android.graphics.drawable.GradientDrawable().apply { setColor(if(primary) cyan else panel); cornerRadius=18f; if(!primary)setStroke(1,Color.rgb(45,62,83)) }; setOnClickListener{action()} }; root.addView(b,LinearLayout.LayoutParams(-1,50).apply { bottomMargin=9 }) }
    private fun showGate() {
        base(if(VaultStore.exists(this)) "解锁你的口令保险箱" else "创建你的口令保险箱")
        val p=field("主密码（至少12位）",true)
        var confirm:EditText?=null
        if(!VaultStore.exists(this)) confirm=field("再次输入主密码",true)
        button(if(VaultStore.exists(this)) "解锁保险箱" else "创建保险箱") {
            try {
                val chars=p.text.toString().toCharArray()
                if(VaultStore.exists(this)) items=VaultStore.unlock(this,chars).toMutableList()
                else { if(p.text.toString()!=confirm?.text.toString()) throw IllegalArgumentException("两次输入不一致"); VaultStore.create(this,chars); items.clear() }
                chars.fill('\u0000'); showHome()
            } catch(e:Exception) { AlertDialog.Builder(this).setMessage(e.message ?: "主密码错误或数据损坏").setPositiveButton("确定",null).show() }
        }
        text("主密码只用于本机加密。忘记主密码无法恢复数据，请妥善保管。",12,muted)
    }
    private fun showHome() {
        base("你的数字口令保险箱")
        text("${items.size} 条已加密保存",13,muted)
        button("＋ 添加账号口令") { editDialog(null) }
        button("⚡ 随机生成口令") { generatorDialog() }
        if(items.isEmpty()) text("保险箱还是空的。添加网站或 APP 账号开始使用。",14,muted)
        items.forEach { item ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(15,12,15,12); background=android.graphics.drawable.GradientDrawable().apply { setColor(panel); cornerRadius=20f; setStroke(1,Color.rgb(39,55,75)) } }
            val name=TextView(this).apply { text=item.site; textSize=17f; setTextColor(white); setTypeface(typeface,1) }; card.addView(name)
            val user=TextView(this).apply { text=item.username; textSize=13f; setTextColor(muted) }; card.addView(user)
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            val copy=Button(this).apply { text="复制密码"; isAllCaps=false; setOnClickListener{copy(item.password)} }; row.addView(copy,LinearLayout.LayoutParams(0,48,1f))
            val edit=Button(this).apply { text="编辑"; isAllCaps=false; setOnClickListener{editDialog(item)} }; row.addView(edit,LinearLayout.LayoutParams(0,48,1f))
            val del=Button(this).apply { text="删除"; isAllCaps=false; setOnClickListener{items.removeAll{it.id==item.id};persist();showHome()} }; row.addView(del,LinearLayout.LayoutParams(0,48,1f))
            card.addView(row); root.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=10})
        }
        space(8)
        button("启用 Android 自动填充", { startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).setData(android.net.Uri.parse("package:$packageName"))) }, false)
        button("导出加密备份") { exportBackup() }
        button("🔒 锁定保险箱", { VaultStore.lock(); items.clear(); showGate() }, false)
        text("自动填充需在系统设置中选择 KeyVault。仅在保险箱解锁期间提供凭据。",12,muted)
    }
    private fun persist(){ try{VaultStore.save(this,items)}catch(e:Exception){Toast.makeText(this,e.message,Toast.LENGTH_LONG).show()} }
    private fun copy(value:String){ val cm=getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager; cm.setPrimaryClip(ClipData.newPlainText("credential",value)); Toast.makeText(this,"已复制，请注意剪贴板安全",Toast.LENGTH_SHORT).show() }
    private fun editDialog(old:Credential?, presetPass:String="") {
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(22,8,22,0)}
        fun input(h:String,v:String="",pass:Boolean=false)=EditText(this).apply{hint=h;setText(v);setTextColor(white);setHintTextColor(muted);inputType=if(pass)InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT;box.addView(this)}
        val site=input("网站 / APP 名称",old?.site.orEmpty());val user=input("账号 / 邮箱",old?.username.orEmpty());val pw=input("口令",old?.password ?: presetPass,true);val note=input("备注",old?.notes.orEmpty())
        AlertDialog.Builder(this).setTitle(if(old==null)"添加口令" else "编辑口令").setView(box).setPositiveButton("加密保存"){_,_->
            if(site.text.isNullOrBlank()||pw.text.isNullOrBlank()){Toast.makeText(this,"网站名称和口令不能为空",Toast.LENGTH_SHORT).show();return@setPositiveButton}
            val c=Credential(old?.id ?: java.util.UUID.randomUUID().toString(),site.text.toString(),user.text.toString(),pw.text.toString(),note.text.toString())
            if(old==null)items.add(c) else {val i=items.indexOfFirst{it.id==old.id};if(i>=0)items[i]=c};persist();showHome()
        }.setNegativeButton("取消",null).show()
    }
    private fun generatorDialog(){
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(20,8,20,0)}
        val len=SeekBar(this).apply{max=56;progress=16};box.addView(TextView(this).apply{text="口令长度：24 位";setTextColor(white)});box.addView(len)
        val output=EditText(this).apply{setTextColor(white);isSingleLine=true};box.addView(output)
        val opts=CheckBox(this).apply{text="包含特殊字符";isChecked=true;setTextColor(white)};box.addView(opts)
        fun generate(){val chars="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"+(if(opts.isChecked)"!@#$%^&*()-_=+" else "");output.setText((1 until len.progress+9).map{chars[rng.nextInt(chars.length)]}.joinToString(""))}
        len.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(s:SeekBar?,p:Int,u:Boolean){box.getChildAt(0).let{(it as TextView).text="口令长度：${p+8} 位"}};override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){generate()}})
        generate()
        AlertDialog.Builder(this).setTitle("安全口令生成器").setView(box).setNeutralButton("重新生成"){_,_->generate()}.setPositiveButton("使用此口令"){_,_->editDialog(null,output.text.toString())}.setNegativeButton("关闭",null).show()
    }
    private fun exportBackup(){
        val f=java.io.File(cacheDir,"keyvault-encrypted-backup.json");f.writeText(java.io.File(filesDir,"vault.bin").readText())
        val uri=androidx.core.content.FileProvider.getUriForFile(this,"$packageName.files",f)
        val intent=android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/json").putExtra(android.content.Intent.EXTRA_STREAM,uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try{startActivity(android.content.Intent.createChooser(intent,"保存加密备份"))}catch(_:Exception){Toast.makeText(this,"无法分享备份",Toast.LENGTH_SHORT).show()}
    }
}
