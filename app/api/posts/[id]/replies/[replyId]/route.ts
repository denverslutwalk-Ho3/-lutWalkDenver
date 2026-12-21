import { NextResponse } from 'next/server';
import { requireAdmin } from '../../../../../../lib/authz';
import { deleteReply } from '../../../../../../lib/repo/posts';

export async function DELETE(
  _request: Request,
  { params }: { params: Promise<{ id: string; replyId: string }> },
) {
  if (!(await requireAdmin())) {
    return NextResponse.json({ error: 'Forbidden' }, { status: 403 });
  }
  const { id, replyId } = await params;
  try {
    const deleted = await deleteReply(id, replyId);
    if (!deleted) return NextResponse.json({ error: 'Reply not found' }, { status: 404 });
    return NextResponse.json({ ok: true });
  } catch (err) {
    console.error('DELETE /api/posts/[id]/replies/[replyId] error:', err);
    return NextResponse.json({ error: 'Failed to delete reply' }, { status: 500 });
  }
}
