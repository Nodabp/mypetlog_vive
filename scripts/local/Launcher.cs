using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Web.Script.Serialization;
using System.Windows.Forms;

class LocalLauncher : Form {
    readonly string root = AppDomain.CurrentDomain.BaseDirectory;
    readonly JavaScriptSerializer json = new JavaScriptSerializer();
    readonly Timer timer = new Timer();
    readonly Label status = new Label(), ports = new Label();
    Button start, front, stop, restart, customer, admin;
    bool closing, pendingRestart, frontendMode, launching;
    DateTime launchTime;
    Dictionary<string, object> latest;
    string Read(Dictionary<string,object> data,string name) { return data != null && data.ContainsKey(name) ? Convert.ToString(data[name]) : ""; }
    Button Button(string text,int x,int y,int width,EventHandler action) {
        var b = new Button { Text=text, Bounds=new Rectangle(x,y,width,44), FlatStyle=FlatStyle.Flat, BackColor=Color.White };
        b.Click += action; Controls.Add(b); return b;
    }
    bool ManagerAlive() {
        try { return !Process.GetProcessById(Convert.ToInt32(latest["controller"])).HasExited; } catch { return false; }
    }
    void StartManager(bool frontend) {
        if (launching || (ManagerAlive() && Read(latest,"phase") != "stopped" && Read(latest,"phase") != "failed")) return;
        frontendMode=frontend;launching=true;launchTime=DateTime.UtcNow;
        var info=new ProcessStartInfo(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System),"WindowsPowerShell\\v1.0\\powershell.exe"),"-NoProfile -ExecutionPolicy Bypass -File \""+Path.GetFullPath(Path.Combine(root,"../../scripts/local/Bootstrap.ps1"))+"\""+(frontend?" -FrontendOnly":""));
        info.UseShellExecute=false;info.CreateNoWindow=true;info.WindowStyle=ProcessWindowStyle.Hidden;
        Process.Start(info);status.Text="실행 요청을 보냈습니다.";start.Enabled=false;front.Enabled=false;
    }
    void StopManager() { File.WriteAllText(Path.Combine(root,"stop.request"),"stop"); }
    void OpenUrl(string url) { Process.Start(new ProcessStartInfo(url) { UseShellExecute=true }); }
    void Tick(object sender,EventArgs args) {
        try {
            string file=Path.Combine(root,"state.json");
            if (File.Exists(file)) latest=json.Deserialize<Dictionary<string,object>>(File.ReadAllText(file));
            string phase=Read(latest,"phase");
            bool alive=ManagerAlive();
            bool busy=alive&&(phase=="starting"||phase=="building"||phase=="running"||phase=="stopping");
            if(busy)frontendMode=Read(latest,"mode")=="frontend";
            if (launching && (busy||DateTime.UtcNow-launchTime>TimeSpan.FromSeconds(8))) launching=false;
            status.Text=latest==null?"종료 상태 — 실행 방식을 선택하세요.":Read(latest,"message");
            if(!alive&&phase=="running")status.Text="실행기가 종료되었습니다. 다시 시작할 수 있습니다.";
            if(launching)status.Text="실행 요청을 처리하고 있습니다...";
            ports.Text="고객 화면: "+Read(latest,"frontend")+" (5173)\nAPI: "+Read(latest,"api")+" (8081)   /   어드민: "+Read(latest,"admin")+" (8082)\n로컬 MySQL: 13306     /   이미지 HTTP: 8090";
            start.Enabled=!busy&&!launching;front.Enabled=!busy&&!launching;stop.Enabled=busy;restart.Enabled=phase=="running"&&alive;
            customer.Enabled=alive&&Read(latest,"frontend")=="실행 중";admin.Enabled=alive&&Read(latest,"admin")=="실행 중";
            if(pendingRestart&&!busy&&!launching){pendingRestart=false;StartManager(frontendMode);}
            if(closing&&!busy&&!launching){timer.Stop();Close();}
        } catch { }
    }
    LocalLauncher() {
        Text="MyPetLog 로컬 실행기";ClientSize=new Size(600,405);MinimumSize=Size;StartPosition=FormStartPosition.CenterScreen;
        Font=new Font("맑은 고딕",10);BackColor=Color.FromArgb(255,254,250);
        string icon=Path.Combine(root,"MyPetLog.ico");if(File.Exists(icon))Icon=new Icon(icon);
        Controls.Add(new Label { Text="mypetlog.  로컬 서버",Font=new Font("맑은 고딕",18,FontStyle.Bold),ForeColor=Color.FromArgb(112,80,184),Bounds=new Rectangle(24,20,550,40) });
        Controls.Add(new Label { Text="전체 시작: 로컬 DB · 파일 저장 · 이미지 서버",Bounds=new Rectangle(26,70,550,26) });
        status.Bounds=new Rectangle(26,112,550,53);Controls.Add(status);
        ports.Bounds=new Rectangle(26,166,550,62);Controls.Add(ports);
        start=Button("전체 시작",26,232,130,(s,e)=>{try{StartManager(false);}catch(Exception ex){MessageBox.Show(ex.Message,"MyPetLog");}});
        start.BackColor=Color.FromArgb(112,80,184);start.ForeColor=Color.White;
        front=Button("프론트만 시작",164,232,130,(s,e)=>{try{StartManager(true);}catch(Exception ex){MessageBox.Show(ex.Message,"MyPetLog");}});
        stop=Button("전체 종료",302,232,130,(s,e)=>{pendingRestart=false;StopManager();});
        restart=Button("다시 시작",440,232,130,(s,e)=>{pendingRestart=true;StopManager();});
        customer=Button("고객 화면 열기",26,290,176,(s,e)=>OpenUrl("http://localhost:5173"));
        admin=Button("어드민 열기",210,290,176,(s,e)=>OpenUrl("http://localhost:8082/login"));
        Button("로그 폴더",394,290,176,(s,e)=>{string folder=Read(latest,"logs");if(!Directory.Exists(folder))folder=root;Process.Start(new ProcessStartInfo("explorer.exe","\""+folder+"\""){UseShellExecute=true});});
        Controls.Add(new Label { Text="창을 닫으면 실행한 서버도 종료합니다. 외부 결제·OAuth·주소 검색은 별도 서비스입니다.",Bounds=new Rectangle(26,350,550,46) });
        FormClosing+=(s,e)=>{if(ManagerAlive()&&Read(latest,"phase")!="stopped"&&Read(latest,"phase")!="failed"){e.Cancel=true;closing=true;pendingRestart=false;StopManager();status.Text="서버 종료를 기다리는 중입니다...";}};
        timer.Interval=700;timer.Tick+=Tick;timer.Start();Tick(this,EventArgs.Empty);
    }
    [STAThread] static void Main() { Application.EnableVisualStyles();Application.SetCompatibleTextRenderingDefault(false);Application.Run(new LocalLauncher()); }
}
