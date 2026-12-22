package tv.home;

import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ForwardingExtractorInput;
import java.io.IOException;

// The Matroska reader skips the Attachments master after reading its ID and size.
public final class FontInput extends ForwardingExtractorInput {
    private final Object source;
    private int tail;
    private long afterId=-1;
    public FontInput(ExtractorInput input,Object owner){super(input);source=owner;}
    private void observe(byte[] data,int offset,int count){
        if(count>8){tail=0;afterId=-1;return;}
        for(int i=0;i<count;i++)tail=(tail<<8)|(data[offset+i]&255);
        if(tail==0x1941a469)afterId=getPosition();
    }
    @Override public void readFully(byte[] b,int off,int len)throws IOException{
        super.readFully(b,off,len);observe(b,off,len);
    }
    @Override public boolean readFully(byte[] b,int off,int len,boolean allow)throws IOException{
        boolean ok=super.readFully(b,off,len,allow);
        if(ok)observe(b,off,len);
        return ok;
    }
    @Override public void skipFully(int n)throws IOException{
        long sizeBytes=getPosition()-afterId;
        if(afterId>=0&&sizeBytes>=1&&sizeBytes<=8&&n>0&&n<=6291456){
            byte[] data=new byte[n];
            super.readFully(data,0,n);
            Fonts.accept(source,data);
        }else super.skipFully(n);
        afterId=-1;tail=0;
    }
}