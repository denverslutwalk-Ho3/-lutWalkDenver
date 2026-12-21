import { NextResponse } from 'next/server';
import { requireMemberOrAdmin } from '../../../../../lib/authz';
import { createReply, listReplies } from '../../../../../lib/repo/posts';

export async function GET(
  _request: Request,
  { params }: { params: Promise<{ id: string }> },
) {
  if (!(await requireMemberOrAdmin())) {
    return NextResponse.json({ error: 'Unauthorized' }, { status: 401 });
  }
  const { id } = await params;
  try {
    const replies = await listReplies(id);
    return NextResponse.json({ replies });
  } catch (err) {
    console.error('GET /api/posts/[id]/replies error:', err);
    return NextResponse.json({ error: 'Failed to load replies' }, { status: 500 });
  }
}

export async function POST(
  request: Request,
  { params }: { params: Promise<{ id: string }> },
) {
  const session = await requireMemberOrAdmin();
  if (!session) {
    return NextResponse.json({ error: 'Unauthorized' }, { status: 401 });
  }
  const { id } = await params;
  try {
    const body = await request.json() as { text?: unknown; sender?: unknown };
    const text = typeof body.text === 'string' ? body.text.trim() : '';
    // The sender label comes from the session role, never from the client.
    const sender = session.role === 'admin' ? 'Organizer' : 'Member';
    if (!text) return NextResponse.json({ error: 'text is required' }, { status: 400 });
    if (text.length > 4000) {
      return NextResponse.json({ error: 'Reply is too long (4000 characters max)' }, { status: 400 });
    }
    const created = await createReply(id, { text, sender });
    if (!created) return NextResponse.json({ error: 'Post not found' }, { status: 404 });
    return NextResponse.json({ id: created.id }, { status: 201 });
  } catch (err) {
    console.error('POST /api/posts/[id]/replies error:', err);
    return NextResponse.json({ error: 'Failed to create reply' }, { status: 500 });
  }
}
